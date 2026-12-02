use std::ffi::c_void;
use std::slice;
use std::sync::atomic::{AtomicUsize, Ordering};
use std::time::Duration;
use yara_x::{Compiler, Rules, Scanner};

static LIVE_RULES: AtomicUsize = AtomicUsize::new(0);
static LIVE_SCANNERS: AtomicUsize = AtomicUsize::new(0);

pub struct RulesHandle {
    rules: Rules,
}

impl Drop for RulesHandle {
    fn drop(&mut self) {
        LIVE_RULES.fetch_sub(1, Ordering::SeqCst);
    }
}

struct ScannerGuard;

impl ScannerGuard {
    fn new() -> Self {
        LIVE_SCANNERS.fetch_add(1, Ordering::SeqCst);
        Self
    }
}

impl Drop for ScannerGuard {
    fn drop(&mut self) {
        LIVE_SCANNERS.fetch_sub(1, Ordering::SeqCst);
    }
}

#[no_mangle]
pub extern "C" fn aegis_yara_version() -> u32 {
    1_250_000
}

#[no_mangle]
pub unsafe extern "C" fn aegis_yara_rules_compile(
    source: *const u8,
    source_len: usize,
) -> *mut c_void {
    if source.is_null() || source_len == 0 || source_len > 1024 * 1024 {
        return std::ptr::null_mut();
    }
    let bytes = unsafe { slice::from_raw_parts(source, source_len) };
    let Ok(text) = std::str::from_utf8(bytes) else {
        return std::ptr::null_mut();
    };
    let mut compiler = Compiler::new();
    if compiler.add_source(text).is_err() {
        return std::ptr::null_mut();
    }
    let handle = Box::new(RulesHandle { rules: compiler.build() });
    LIVE_RULES.fetch_add(1, Ordering::SeqCst);
    Box::into_raw(handle).cast()
}

#[no_mangle]
pub unsafe extern "C" fn aegis_yara_scan(
    handle: *mut c_void,
    data: *const u8,
    data_len: usize,
    timeout_ms: u64,
    matched: *mut bool,
) -> i32 {
    if handle.is_null() || matched.is_null() || (data.is_null() && data_len != 0) {
        return -1;
    }
    if data_len > 32 * 1024 * 1024 || timeout_ms == 0 || timeout_ms > 30_000 {
        return -1;
    }
    let rules = unsafe { &(*(handle.cast::<RulesHandle>())).rules };
    let bytes: &[u8] = if data_len == 0 {
        &[]
    } else {
        unsafe { slice::from_raw_parts(data, data_len) }
    };
    let _guard = ScannerGuard::new();
    let mut scanner = Scanner::new(rules);
    scanner.set_timeout(Duration::from_millis(timeout_ms));
    match scanner.scan(bytes) {
        Ok(results) => {
            unsafe { *matched = results.matching_rules().next().is_some() };
            0
        }
        Err(error) => {
            let message = error.to_string();
            if message.to_ascii_lowercase().contains("timeout") { -2 } else { -3 }
        }
    }
}

#[no_mangle]
pub unsafe extern "C" fn aegis_yara_rules_destroy(handle: *mut c_void) {
    if !handle.is_null() {
        drop(unsafe { Box::from_raw(handle.cast::<RulesHandle>()) });
    }
}

#[no_mangle]
pub extern "C" fn aegis_yara_live_rules() -> usize {
    LIVE_RULES.load(Ordering::SeqCst)
}

#[no_mangle]
pub extern "C" fn aegis_yara_live_scanners() -> usize {
    LIVE_SCANNERS.load(Ordering::SeqCst)
}
