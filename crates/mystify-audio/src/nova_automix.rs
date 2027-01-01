//! Nova-inspired Automix transition engine ported from Nova's
//! `TransitionFilterProcessor.kt`, `DesktopTransitionEcho.kt`, and
//! `DesktopTransitionRide.kt`.
//!
//! Includes:
//! - 24 dB/oct topology-preserving transform (TPT) Butterworth state-variable
//!   filters (two cascaded 2nd-order sections) with logarithmic cutoff glide.
//! - Darkening/thinning feedback echo-out tail with zero audio-thread allocation.
//! - Four curated DJ transition styles (`FilterSweep`, `BassHandoff`,
//!   `VocalSafe`, `EchoOut`) plus `Off`.

use serde::{Deserialize, Serialize};
use std::f32::consts::{FRAC_PI_2, PI};

/// Maximum echo-out delay supported without allocating on the audio thread.
const MAX_ECHO_SECS: f32 = 1.0;
const ECHO_FEEDBACK: f32 = 0.42;
const ECHO_WET: f32 = 0.50;
const ECHO_LP_HZ: f32 = 3400.0;
const ECHO_HP_HZ: f32 = 180.0;
const OPEN_HZ: f32 = 20_000.0;
const OFF_HZ: f32 = 20.0;
const MIN_HZ: f32 = 80.0;
const MAX_HP_HZ: f32 = 2400.0;
const BASS_CEIL_HZ: f32 = 220.0;
/// 24 dB/oct Butterworth Q factors for two cascaded 2nd-order sections.
const BUTTERWORTH_Q: [f32; 2] = [0.5411961, 1.3065630];

#[inline]
fn clean(v: f32) -> f32 {
    if v.is_finite() { v } else { 0.0 }
}

/// Transition preset derived from Nova's Automix planner and filter ride.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
pub enum NovaAutomixStyle {
    #[default]
    Off,
    /// Smooth 24 dB/oct low-pass sweep on outgoing track with gentle entry rise.
    FilterSweep,
    /// Classic DJ bass swap: swaps low end cleanly at the transition midpoint.
    BassHandoff,
    /// Pulls overlapping vocals apart using subtle complementary high/low shelving.
    VocalSafe,
    /// Holds the outgoing beat and rides out a darkening feedback echo tail.
    EchoOut,
}

impl NovaAutomixStyle {
    pub const ALL: [Self; 5] = [
        Self::Off,
        Self::FilterSweep,
        Self::BassHandoff,
        Self::VocalSafe,
        Self::EchoOut,
    ];

    pub fn index(self) -> usize {
        Self::ALL.iter().position(|&s| s == self).unwrap_or(0)
    }

    pub fn from_index(i: usize) -> Self {
        Self::ALL.get(i).copied().unwrap_or(Self::Off)
    }

    pub fn label(self) -> &'static str {
        match self {
            Self::Off => "Off",
            Self::FilterSweep => "Filter Sweep",
            Self::BassHandoff => "Bass Handoff",
            Self::VocalSafe => "Vocal Safe",
            Self::EchoOut => "Echo Out",
        }
    }

    pub fn is_active(self) -> bool {
        self != Self::Off
    }
}

/// 2-stage (24 dB/oct) TPT Butterworth State-Variable Filter (low-pass + high-pass)
/// with per-channel integrator states.
#[derive(Clone)]
pub(crate) struct TptFilter {
    fs: f32,
    channels: usize,
    lp_hz: f32,
    hp_hz: f32,
    lp_a: [(f32, f32, f32); 2],
    hp_a: [(f32, f32, f32, f32); 2],
    /// `[stage * 2 + 0]` = ic1eq, `[stage * 2 + 1]` = ic2eq per channel.
    lp_state: Vec<[f32; 4]>,
    hp_state: Vec<[f32; 4]>,
}

impl TptFilter {
    pub(crate) fn new(sample_rate: f32, channels: usize) -> Self {
        let fs = clean(sample_rate).max(1000.0);
        let ch = channels.max(1);
        let mut f = Self {
            fs,
            channels: ch,
            lp_hz: OPEN_HZ,
            hp_hz: OFF_HZ,
            lp_a: [(0.0, 0.0, 0.0); 2],
            hp_a: [(0.0, 0.0, 0.0, 0.0); 2],
            lp_state: vec![[0.0; 4]; ch],
            hp_state: vec![[0.0; 4]; ch],
        };
        f.recompute();
        f
    }

    pub(crate) fn reset(&mut self) {
        self.lp_hz = OPEN_HZ;
        self.hp_hz = OFF_HZ;
        for s in &mut self.lp_state {
            *s = [0.0; 4];
        }
        for s in &mut self.hp_state {
            *s = [0.0; 4];
        }
        self.recompute();
    }

    pub(crate) fn set_cutoffs(&mut self, lp_hz: f32, hp_hz: f32) {
        let max_nyq = (self.fs * 0.45).max(MIN_HZ);
        self.lp_hz = clean(lp_hz).clamp(MIN_HZ, max_nyq.min(OPEN_HZ));
        self.hp_hz = clean(hp_hz).clamp(OFF_HZ, max_nyq.min(MAX_HP_HZ));
        self.recompute();
    }

    fn recompute(&mut self) {
        let nyq = (self.fs * 0.45).max(MIN_HZ);
        let lp_f = self.lp_hz.clamp(MIN_HZ, nyq);
        let hp_f = self.hp_hz.clamp(OFF_HZ, nyq);
        let glp = (PI * lp_f / self.fs).tan();
        let ghp = (PI * hp_f / self.fs).tan();
        for i in 0..2 {
            let k = 1.0 / BUTTERWORTH_Q[i];
            let a1 = 1.0 / (1.0 + glp * (glp + k));
            let a2 = glp * a1;
            let a3 = glp * a2;
            self.lp_a[i] = (a1, a2, a3);

            let ha1 = 1.0 / (1.0 + ghp * (ghp + k));
            let ha2 = ghp * ha1;
            let ha3 = ghp * ha2;
            self.hp_a[i] = (ha1, ha2, ha3, k);
        }
    }

    #[inline]
    pub(crate) fn process(&mut self, ch: usize, input: f32) -> f32 {
        if ch >= self.channels {
            return clean(input);
        }
        let mut x = clean(input);

        // Cascaded low-pass when active
        if self.lp_hz < (self.fs * 0.44).min(OPEN_HZ - 100.0) {
            let s = &mut self.lp_state[ch];
            for stage in 0..2 {
                let (a1, a2, a3) = self.lp_a[stage];
                let ic1 = s[stage * 2];
                let ic2 = s[stage * 2 + 1];
                let v3 = x - ic2;
                let v1 = a1 * ic1 + a2 * v3;
                let v2 = ic2 + a2 * ic1 + a3 * v3;
                s[stage * 2] = clean(2.0 * v1 - ic1);
                s[stage * 2 + 1] = clean(2.0 * v2 - ic2);
                x = v2;
            }
        }

        // Cascaded high-pass when active
        if self.hp_hz > OFF_HZ + 4.0 {
            let s = &mut self.hp_state[ch];
            for stage in 0..2 {
                let (a1, a2, a3, k) = self.hp_a[stage];
                let ic1 = s[stage * 2];
                let ic2 = s[stage * 2 + 1];
                let v3 = x - ic2;
                let v1 = a1 * ic1 + a2 * v3;
                let v2 = ic2 + a2 * ic1 + a3 * v3;
                s[stage * 2] = clean(2.0 * v1 - ic1);
                s[stage * 2 + 1] = clean(2.0 * v2 - ic2);
                x = x - k * v1 - v2;
            }
        }
        clean(x)
    }
}

/// One-pole filter coefficient helper matching Nova's `onePole`.
#[inline]
fn one_pole_coeff(cutoff_hz: f32, fs: f32) -> f32 {
    let w = (2.0 * PI * cutoff_hz / fs.max(1000.0)).clamp(0.0001, 1.5);
    (1.0 - (-w).exp()).clamp(0.0, 1.0)
}

/// Logarithmic frequency glide from `from_hz` to `to_hz` at normalized `t` (0..1).
#[inline]
fn glide_hz(from_hz: f32, to_hz: f32, t: f32) -> f32 {
    let t = t.clamp(0.0, 1.0);
    let a = from_hz.max(1.0).ln();
    let b = to_hz.max(1.0).ln();
    (a + (b - a) * t).exp()
}

#[inline]
fn eq_power_in(p: f32) -> f32 {
    (p.clamp(0.0, 1.0) * FRAC_PI_2).sin()
}

#[inline]
fn eq_power_out(p: f32) -> f32 {
    (p.clamp(0.0, 1.0) * FRAC_PI_2).cos()
}

/// Pre-allocated Nova Automix runtime owned by `Blender`.
pub(crate) struct NovaMixer {
    channels: usize,
    out_filter: TptFilter,
    in_filter: TptFilter,
    echo_ring: Vec<f32>,
    echo_cursor: usize,
    echo_delay_samples: usize,
    echo_lp: Vec<f32>,
    echo_hp: Vec<f32>,
    echo_lp_coeff: f32,
    echo_hp_coeff: f32,
}

impl NovaMixer {
    pub(crate) fn new(sample_rate: f32, channels: usize) -> Self {
        let fs = clean(sample_rate).max(1000.0);
        let ch = channels.max(1);
        let max_frames = (fs * MAX_ECHO_SECS).ceil() as usize + 4;
        // Default 375 ms (1/2 beat at 80 BPM / 3/4 beat at 120 BPM) echo tail.
        let default_delay_frames = ((fs * 0.375).round() as usize).clamp(1, max_frames - 2);
        Self {
            channels: ch,
            out_filter: TptFilter::new(fs, ch),
            in_filter: TptFilter::new(fs, ch),
            echo_ring: vec![0.0; max_frames * ch],
            echo_cursor: 0,
            echo_delay_samples: default_delay_frames * ch,
            echo_lp: vec![0.0; ch],
            echo_hp: vec![0.0; ch],
            echo_lp_coeff: one_pole_coeff(ECHO_LP_HZ, fs),
            echo_hp_coeff: one_pole_coeff(ECHO_HP_HZ, fs),
        }
    }

    pub(crate) fn reset(&mut self) {
        self.out_filter.reset();
        self.in_filter.reset();
        self.echo_ring.fill(0.0);
        self.echo_cursor = 0;
        self.echo_lp.fill(0.0);
        self.echo_hp.fill(0.0);
    }

    /// Computes paired outgoing/incoming gain shapes matching Nova's `DesktopTransitionRide.gains`.
    pub(crate) fn gains(style: NovaAutomixStyle, progress: f32) -> (f32, f32) {
        let p = clean(progress).clamp(0.0, 1.0);
        match style {
            NovaAutomixStyle::Off => (eq_power_out(p), eq_power_in(p)),
            NovaAutomixStyle::FilterSweep => {
                (eq_power_out(p.powf(0.85)), eq_power_in(p.powf(1.15)))
            }
            NovaAutomixStyle::BassHandoff => {
                let swap = 0.5;
                let g_in = eq_power_in((p / swap).min(1.0));
                let g_out = if p <= 0.45 {
                    1.0
                } else {
                    eq_power_out((p - 0.45) / 0.55)
                };
                (g_out, g_in)
            }
            NovaAutomixStyle::VocalSafe => {
                (eq_power_out(p.powf(1.35)), eq_power_in(p.powf(0.80)))
            }
            NovaAutomixStyle::EchoOut => {
                let dry_out = if p < 0.48 {
                    1.0
                } else {
                    (1.0 - (p - 0.48) / 0.14).clamp(0.0, 1.0)
                };
                let g_in = eq_power_in(p.powf(1.05));
                (dry_out, g_in)
            }
        }
    }

    /// Updates both 24 dB/oct filters at control rate (e.g., every 32 frames).
    pub(crate) fn update_filters(&mut self, style: NovaAutomixStyle, progress: f32) {
        let p = clean(progress).clamp(0.0, 1.0);
        match style {
            NovaAutomixStyle::Off => {
                self.out_filter.set_cutoffs(OPEN_HZ, OFF_HZ);
                self.in_filter.set_cutoffs(OPEN_HZ, OFF_HZ);
            }
            NovaAutomixStyle::FilterSweep => {
                let out_lp = glide_hz(OPEN_HZ, 260.0, p.powf(1.4));
                let in_hp = glide_hz(280.0, OFF_HZ, (p / 0.65).min(1.0));
                self.out_filter.set_cutoffs(out_lp, OFF_HZ);
                self.in_filter.set_cutoffs(OPEN_HZ, in_hp);
            }
            NovaAutomixStyle::BassHandoff => {
                let swap_w = 0.16;
                let handover = ((p - (0.5 - swap_w)) / swap_w).clamp(0.0, 1.0);
                let out_hp = glide_hz(OFF_HZ, BASS_CEIL_HZ, handover);
                let out_lp = glide_hz(OPEN_HZ, 1400.0, ((p - 0.5) / 0.5).clamp(0.0, 1.0).powf(1.2));
                let in_hp = glide_hz(BASS_CEIL_HZ, OFF_HZ, handover);
                self.out_filter.set_cutoffs(out_lp, out_hp);
                self.in_filter.set_cutoffs(OPEN_HZ, in_hp);
            }
            NovaAutomixStyle::VocalSafe => {
                let out_lp = glide_hz(OPEN_HZ, 1200.0, p.powf(1.1));
                let in_hp = glide_hz(520.0, OFF_HZ, (p / 0.72).min(1.0));
                self.out_filter.set_cutoffs(out_lp, OFF_HZ);
                self.in_filter.set_cutoffs(OPEN_HZ, in_hp);
            }
            NovaAutomixStyle::EchoOut => {
                let out_hp = glide_hz(OFF_HZ, BASS_CEIL_HZ, ((p - 0.30) / 0.25).clamp(0.0, 1.0));
                self.out_filter.set_cutoffs(OPEN_HZ, out_hp);
                self.in_filter.set_cutoffs(OPEN_HZ, OFF_HZ);
            }
        }
    }

    /// Mixes one full frame (`from` + `to` -> `out`) with Nova's filter ride and optional echo-out tail.
    #[inline]
    pub(crate) fn mix_frame(
        &mut self,
        style: NovaAutomixStyle,
        progress: f32,
        from: &[f32],
        to: &[f32],
        out: &mut [f32],
    ) {
        let (g_out, g_in) = Self::gains(style, progress);
        let echo_active = style == NovaAutomixStyle::EchoOut;
        let send = if echo_active {
            if progress >= 0.32 && progress <= 0.58 { 0.85 } else { 0.0 }
        } else {
            0.0
        };
        let tail_fade = if echo_active {
            (1.0 - ((progress - 0.88) / 0.12).clamp(0.0, 1.0)).clamp(0.0, 1.0)
        } else {
            0.0
        };
        let ring_len = self.echo_ring.len();
        let ch_count = out.len().min(self.channels);
        for c in 0..ch_count {
            let f_raw = clean(*from.get(c).unwrap_or(&0.0));
            let t_raw = clean(*to.get(c).unwrap_or(&0.0));
            let f_filt = self.out_filter.process(c, f_raw);
            let t_filt = self.in_filter.process(c, t_raw);
            let mut mixed = f_filt * g_out + t_filt * g_in;

            // Keep the ring advancing cleanly during EchoOut transitions.
            if ring_len > self.echo_delay_samples && echo_active {
                let read_idx = if self.echo_cursor >= self.echo_delay_samples {
                    self.echo_cursor - self.echo_delay_samples
                } else {
                    self.echo_cursor + ring_len - self.echo_delay_samples
                };
                let mut delayed = self.echo_ring[read_idx];
                // Darken & thin each echo repeat (Nova one-pole LP/HP damping).
                self.echo_lp[c] += self.echo_lp_coeff * (delayed - self.echo_lp[c]);
                self.echo_hp[c] += self.echo_hp_coeff * (self.echo_lp[c] - self.echo_hp[c]);
                delayed = clean(self.echo_lp[c] - self.echo_hp[c]);
                self.echo_ring[self.echo_cursor] = clean(f_filt * send + delayed * ECHO_FEEDBACK);
                self.echo_cursor = (self.echo_cursor + 1) % ring_len;
                mixed += delayed * ECHO_WET * tail_fade;
            }
            out[c] = clean(mixed);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn all_styles_produce_finite_audio_across_full_blend() {
        for style in NovaAutomixStyle::ALL {
            let mut mx = NovaMixer::new(48_000.0, 2);
            let mut out = [0.0; 2];
            for i in 0..4800 {
                let p = i as f32 / 4800.0;
                if i % 32 == 0 {
                    mx.update_filters(style, p);
                }
                let s1 = (i as f32 * 0.05).sin() * 0.5;
                let s2 = (i as f32 * 0.09).sin() * 0.5;
                mx.mix_frame(style, p, &[s1, -s1], &[s2, s2], &mut out);
                assert!(out[0].is_finite() && out[1].is_finite(), "{style:?} produced NaN/Inf at {i}");
            }
        }
    }

    #[test]
    fn nan_input_never_breaks_filter_or_echo_state() {
        let mut mx = NovaMixer::new(44_100.0, 2);
        mx.update_filters(NovaAutomixStyle::EchoOut, 0.45);
        let mut out = [0.0; 2];
        mx.mix_frame(NovaAutomixStyle::EchoOut, 0.45, &[f32::NAN, f32::INFINITY], &[f32::NEG_INFINITY, 0.1], &mut out);
        assert!(out[0].is_finite() && out[1].is_finite());
        mx.mix_frame(NovaAutomixStyle::EchoOut, 0.50, &[0.2, -0.2], &[0.1, 0.1], &mut out);
        assert!(out[0].is_finite() && out[1].is_finite());
    }

    #[test]
    fn echo_out_keeps_ringing_after_outgoing_fades_out() {
        let mut mx = NovaMixer::new(48_000.0, 2);
        let mut out = [0.0; 2];
        // Feed signal while echo send is active (p = 0.32..0.58)
        for i in 0..2400 {
            let p = 0.35 + (i as f32 / 2400.0) * 0.15;
            if i % 32 == 0 {
                mx.update_filters(NovaAutomixStyle::EchoOut, p);
            }
            let s = (i as f32 * 0.08).sin() * 0.8;
            mx.mix_frame(NovaAutomixStyle::EchoOut, p, &[s, s], &[0.0, 0.0], &mut out);
        }
        // Now mute both tracks past dry cutoff and verify echo energy remains
        let mut tail_energy = 0.0f32;
        for i in 0..22000 {
            let p = 0.65 + (i as f32 / 22000.0) * 0.22;
            if i % 32 == 0 {
                mx.update_filters(NovaAutomixStyle::EchoOut, p);
            }
            mx.mix_frame(NovaAutomixStyle::EchoOut, p, &[0.0, 0.0], &[0.0, 0.0], &mut out);
            tail_energy += out[0].abs();
        }
        assert!(tail_energy > 0.5, "echo tail should ring after outgoing dry cuts out: {tail_energy}");
    }

    #[test]
    fn bass_handoff_gains_cross_cleanly() {
        let (o0, i0) = NovaMixer::gains(NovaAutomixStyle::BassHandoff, 0.0);
        let (o1, i1) = NovaMixer::gains(NovaAutomixStyle::BassHandoff, 1.0);
        assert!((o0 - 1.0).abs() < 1e-4 && i0.abs() < 1e-4);
        assert!(o1.abs() < 1e-4 && (i1 - 1.0).abs() < 1e-4);
    }
}
