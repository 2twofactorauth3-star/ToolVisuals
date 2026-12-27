use super::Axis;
use std::arch::x86_64::*;

struct Block {
    first: [i32; 8],
    second: [i32; 8],
    weights: [i32; 8],
}

pub(super) struct Plan {
    half: bool,
    blocks: Vec<Block>,
}

impl Plan {
    pub(super) fn new(xs: &[Axis], sw: usize) -> Plan {
        let half = xs.len() * 2 == sw;
        if half {
            return Plan { half, blocks: Vec::new() };
        }
        let blocks = xs.chunks_exact(8).map(|chunk| Block {
            first: std::array::from_fn(|i| chunk[i].first as i32),
            second: std::array::from_fn(|i| chunk[i].second as i32),
            weights: std::array::from_fn(|i| chunk[i].weight as i32 * 0x10001),
        }).collect();
        Plan { half, blocks }
    }

    #[target_feature(enable = "avx2")]
    pub(super) unsafe fn horizontal(&self, src: &[u32], xs: &[Axis], dst: &mut [u32]) {
        let n = dst.len() / 8 * 8;
        if self.half {
            for (input, output) in src.chunks_exact(16).zip(dst.chunks_exact_mut(8)) {
                let a = _mm256_loadu_si256(input.as_ptr().cast());
                let b = _mm256_loadu_si256(input.as_ptr().add(8).cast());
                let a = _mm256_shuffle_epi32::<0xd8>(a);
                let b = _mm256_shuffle_epi32::<0xd8>(b);
                let pairs = _mm256_avg_epu8(_mm256_unpacklo_epi64(a, b), _mm256_unpackhi_epi64(a, b));
                let result = _mm256_permute4x64_epi64::<0xd8>(pairs);
                _mm256_storeu_si256(output.as_mut_ptr().cast(), result);
            }
        } else {
            for (block, output) in self.blocks.iter().zip(dst.chunks_exact_mut(8)) {
                // Both index arrays come from sample(), clamped to this row's width.
                let left = _mm256_loadu_si256(block.first.as_ptr().cast());
                let right = _mm256_loadu_si256(block.second.as_ptr().cast());
                let w = _mm256_loadu_si256(block.weights.as_ptr().cast());
                let a = _mm256_i32gather_epi32::<4>(src.as_ptr().cast(), left);
                let b = _mm256_i32gather_epi32::<4>(src.as_ptr().cast(), right);
                _mm256_storeu_si256(output.as_mut_ptr().cast(), blend(a, b, w));
            }
        }
        super::horizontal(src, &xs[n..], &mut dst[n..]);
    }
}

// Each 16-bit lane has room for the full weighted sum including rounding.
// The signed difference may wrap, but 256*a + (b-a)*w + 128 fits in u16.
#[target_feature(enable = "avx2")]
unsafe fn weighted(a: __m256i, b: __m256i, w: __m256i) -> __m256i {
    let delta = _mm256_mullo_epi16(_mm256_sub_epi16(b, a), w);
    let value = _mm256_add_epi16(_mm256_slli_epi16::<8>(a), delta);
    _mm256_add_epi16(value, _mm256_set1_epi16(128))
}

#[target_feature(enable = "avx2")]
unsafe fn blend(a: __m256i, b: __m256i, w: __m256i) -> __m256i {
    let mask = _mm256_set1_epi16(255);
    let rb = weighted(_mm256_and_si256(a, mask), _mm256_and_si256(b, mask), w);
    let ga = weighted(_mm256_srli_epi16::<8>(a), _mm256_srli_epi16::<8>(b), w);
    _mm256_or_si256(_mm256_srli_epi16::<8>(rb), _mm256_andnot_si256(mask, ga))
}

#[target_feature(enable = "avx2")]
pub(super) unsafe fn vertical(a: &[u32], b: &[u32], weight: u32, dst: &mut [u32]) {
    let rgb = _mm256_broadcastsi128_si256(_mm_setr_epi8(
        2, 1, 0, -1, 6, 5, 4, -1, 10, 9, 8, -1, 14, 13, 12, -1,
    ));
    let w = _mm256_set1_epi16(weight as i16);
    let rows = a.chunks_exact(8).zip(b.chunks_exact(8));
    for ((upper, lower), output) in rows.zip(dst.chunks_exact_mut(8)) {
        let u = _mm256_loadu_si256(upper.as_ptr().cast());
        let l = _mm256_loadu_si256(lower.as_ptr().cast());
        let pixels = match weight {
            0 => u,
            128 => _mm256_avg_epu8(u, l),
            _ => blend(u, l, w),
        };
        _mm256_storeu_si256(output.as_mut_ptr().cast(), _mm256_shuffle_epi8(pixels, rgb));
    }
    let n = dst.len() / 8 * 8;
    super::vertical(&a[n..], &b[n..], weight, &mut dst[n..]);
}
