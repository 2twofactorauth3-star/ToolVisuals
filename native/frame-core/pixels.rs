use std::slice;

#[cfg(target_arch = "x86_64")]
#[path = "avx2.rs"]
mod avx2;

const MAX_PIXELS: usize = 16_777_216;

#[inline(always)]
fn rgb(value: u32) -> u32 {
    ((value & 255) << 16) | (value & 65280) | ((value >> 16) & 255)
}

#[derive(Clone, Copy)]
struct Axis {
    first: usize,
    second: usize,
    weight: u32,
}

fn sample(pos: usize, input: usize, output: usize) -> Axis {
    let center = ((pos * 2 + 1) * input * 128 + output / 2) / output;
    let fixed = center.saturating_sub(128).min((input - 1) << 8);
    let first = fixed >> 8;
    Axis { first, second: (first + 1).min(input - 1), weight: (fixed & 255) as u32 }
}

#[inline(always)]
fn blend(a: u32, b: u32, w: u32) -> u32 {
    let rb = ((a & 0xff00ff) * (256 - w) + (b & 0xff00ff) * w + 0x800080) >> 8;
    let g = ((a & 0xff00) * (256 - w) + (b & 0xff00) * w + 0x8000) >> 8;
    (rb & 0xff00ff) | (g & 0xff00)
}

fn horizontal(src: &[u32], xs: &[Axis], dst: &mut [u32]) {
    for (out, x) in dst.iter_mut().zip(xs) {
        *out = blend(src[x.first], src[x.second], x.weight);
    }
}

fn vertical(a: &[u32], b: &[u32], weight: u32, dst: &mut [u32]) {
    for ((out, upper), lower) in dst.iter_mut().zip(a).zip(b) {
        *out = rgb(blend(*upper, *lower, weight));
    }
}

struct Row {
    index: Option<usize>,
    pixels: Vec<u32>,
}

impl Row {
    fn new(width: usize) -> Row {
        Row { index: None, pixels: vec![0; width] }
    }
}

fn convert(src: &[u32], sw: usize, sh: usize, dst: &mut [u32], dw: usize, dh: usize) {
    if sw == dw && sh == dh {
        for (row, out) in src.chunks_exact(sw).rev().zip(dst.chunks_exact_mut(dw)) {
            for (p, value) in out.iter_mut().zip(row) {
                *p = rgb(*value);
            }
        }
        return;
    }
    let (w, h) = if dw * sh <= dh * sw {
        (dw, ((sh * dw + sw / 2) / sw).max(1))
    } else {
        (((sw * dh + sh / 2) / sh).max(1), dh)
    };
    let left = (dw - w) / 2;
    let top = (dh - h) / 2;
    dst[..top * dw].fill(0);
    dst[(top + h) * dw..].fill(0);
    let xs: Vec<_> = (0..w).map(|x| sample(x, sw, w)).collect();
    #[cfg(target_arch = "x86_64")]
    let vectors = (w >= 8 && is_x86_feature_detected!("avx2")).then(|| avx2::Plan::new(&xs, sw));
    #[cfg(target_arch = "x86_64")]
    let direct = vectors.is_none() && sh >= h * 2;
    #[cfg(not(target_arch = "x86_64"))]
    let direct = sh >= h * 2;
    let mut rows = std::array::from_fn::<_, 2, _>(|_| Row::new(if direct { 0 } else { w }));
    for y in 0..h {
        let v = sample(y, sh, h);
        let row = &mut dst[(top + y) * dw..(top + y + 1) * dw];
        row[..left].fill(0);
        row[left + w..].fill(0);
        let out = &mut row[left..left + w];
        if direct {
            // At 2:1 or smaller, scalar filtering never needs a row twice.
            let a = (sh - 1 - v.first) * sw;
            let b = (sh - 1 - v.second) * sw;
            for (p, u) in out.iter_mut().zip(&xs) {
                let upper = blend(src[a + u.first], src[a + u.second], u.weight);
                let lower = blend(src[b + u.first], src[b + u.second], u.weight);
                *p = rgb(blend(upper, lower, v.weight));
            }
            continue;
        }
        // Adjacent source rows use opposite slots. During upscaling one or
        // both filtered rows can be reused without rounding a second time.
        for index in [v.first, v.second] {
            let slot = &mut rows[index & 1];
            if slot.index == Some(index) || (index != v.first && v.weight == 0) {
                continue;
            }
            slot.index = Some(index);
            let start = (sh - 1 - index) * sw;
            let input = &src[start..start + sw];
            #[cfg(target_arch = "x86_64")]
            if let Some(plan) = &vectors {
                unsafe { plan.horizontal(input, &xs, &mut slot.pixels) };
                continue;
            }
            horizontal(input, &xs, &mut slot.pixels);
        }
        let a = &rows[v.first & 1].pixels;
        let b = &rows[v.second & 1].pixels;
        #[cfg(target_arch = "x86_64")]
        if vectors.is_some() {
            unsafe { avx2::vertical(a, b, v.weight, out) };
            continue;
        }
        vertical(a, b, v.weight, out);
    }
}

fn valid(ptr: *const u32, width: usize, height: usize, bytes: usize) -> bool {
    !ptr.is_null() && ptr.is_aligned() && width > 0 && height > 0 && width <= 32768
        && height <= 32768 && width * height <= MAX_PIXELS && bytes == width * height * 4
}

#[no_mangle]
pub unsafe extern "C" fn tv_pixels(
    src: *const u32, sw: usize, sh: usize, input: usize,
    dst: *mut u32, dw: usize, dh: usize, output: usize,
) -> u32 {
    if !valid(src, sw, sh, input) || !valid(dst, dw, dh, output) {
        return 0;
    }
    let a = src as usize;
    let b = dst as usize;
    if a.saturating_add(input) > b && b.saturating_add(output) > a {
        return 0;
    }
    convert(slice::from_raw_parts(src, sw * sh), sw, sh,
            slice::from_raw_parts_mut(dst, dw * dh), dw, dh);
    1
}
