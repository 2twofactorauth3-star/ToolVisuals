use std::slice;

#[no_mangle]
pub unsafe extern "C" fn tv_summary(values: *mut f64, count: usize, out: *mut f64) -> u32 {
    if values.is_null() || out.is_null() || !values.is_aligned() || !out.is_aligned()
        || count == 0 || count > 32768 {
        return 0;
    }
    let frames = slice::from_raw_parts_mut(values, count);
    let mut total = 0.0;
    let mut over25 = 0;
    let mut over50 = 0;
    for &ms in frames.iter() {
        if !ms.is_finite() || ms <= 0.0 {
            return 0;
        }
        total += ms;
        over25 += (ms > 25.0) as usize;
        over50 += (ms > 50.0) as usize;
    }
    let index95 = (count * 95).div_ceil(100) - 1;
    let index99 = (count * 99).div_ceil(100) - 1;
    let (_, pivot, upper) = frames.select_nth_unstable_by(index95, f64::total_cmp);
    let p95 = *pivot;
    if index99 > index95 {
        upper.select_nth_unstable_by(index99 - index95 - 1, f64::total_cmp);
    }
    let worst = count.div_ceil(100);
    let tail = &mut frames[count - worst..];
    tail.sort_unstable_by(f64::total_cmp);
    let sum: f64 = tail.iter().rev().sum();
    let result = [
        total / count as f64,
        p95,
        frames[index99],
        frames[count - 1],
        over25 as f64,
        over50 as f64,
        1000.0 * worst as f64 / sum,
    ];
    std::ptr::copy(result.as_ptr(), out, result.len());
    1
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn matches_sorted_reference() {
        for n in (1..=501).chain([1024, 8191, 32768]) {
            let mut input: Vec<_> = (0..n)
                .map(|i| ((i * 19 + 3) % 79 + 1) as f64 / 1.25)
                .collect();
            let mut sorted = input.clone();
            sorted.sort_unstable_by(f64::total_cmp);
            let mut out = [0.0; 7];
            assert_eq!(unsafe { tv_summary(input.as_mut_ptr(), n, out.as_mut_ptr()) }, 1);
            let k = n.div_ceil(100);
            let sum: f64 = sorted.iter().rev().take(k).sum();
            assert_eq!(out[1], sorted[(95 * n).div_ceil(100) - 1]);
            assert_eq!(out[2], sorted[(99 * n).div_ceil(100) - 1]);
            assert_eq!(out[3], sorted[n - 1]);
            assert_eq!(out[6], 1000.0 * k as f64 / sum);
        }
    }
}
