mod pixels;
mod stats;

#[no_mangle]
pub extern "C" fn tv_frame_abi() -> u32 {
    1
}
