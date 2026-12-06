use std::collections::HashMap;
use std::ffi::c_void;
use std::slice;
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::{Arc, Mutex, OnceLock};
use std::time::Duration;
use yara_x::{Compiler, Rules, Scanner};

const MAX_RULE_BYTES: usize = 1024 * 1024;
const MAX_SCAN_BYTES: usize = 32 * 1024 * 1024;
const MAX_TIMEOUT_MS: u64 = 30_000;
static NEXT_HANDLE: AtomicUsize = AtomicUsize::new(1);
static LIVE_SCANNERS: AtomicUsize = AtomicUsize::new(0);
static RULES: OnceLock<Mutex<HashMap<usize, Arc<Rules>>>> = OnceLock::new();

fn registry() -> &'static Mutex<HashMap<usize, Arc<Rules>>> {
    RULES.get_or_init(|| Mutex::new(HashMap::new()))
}
fn new_handle() -> Option<usize> {
    NEXT_HANDLE.fetch_update(Ordering::Relaxed, Ordering::Relaxed, |current| {
        current.checked_add(1).filter(|next| *next != 0)
    }).ok()
}
fn handle_key(handle: *mut c_void) -> Option<usize> {
    let key = handle as usize;
    if key == 0 { None } else { Some(key) }
}
struct ScannerGuard;
impl ScannerGuard {
    fn new() -> Self { LIVE_SCANNERS.fetch_add(1, Ordering::SeqCst); Self }
}
impl Drop for ScannerGuard {
    fn drop(&mut self) { LIVE_SCANNERS.fetch_sub(1, Ordering::SeqCst); }
}

#[no_mangle]
pub extern "C" fn aegis_yara_version() -> u32 { 1_250_000 }

/// Compile rules and return an opaque registry token through out_handle.
#[no_mangle]
pub unsafe extern "C" fn aegis_yara_rules_compile(
    source: *const u8, source_len: usize, out_handle: *mut *mut c_void,
) -> i32 {
    if out_handle.is_null() { return -1; }
    unsafe { *out_handle = std::ptr::null_mut(); }
    if source.is_null() || source_len == 0 || source_len > MAX_RULE_BYTES { return -1; }
    let bytes = unsafe { slice::from_raw_parts(source, source_len) };
    let Ok(text) = std::str::from_utf8(bytes) else { return -1; };
    let mut compiler = Compiler::new();
    if compiler.add_source(text).is_err() { return -3; }
    let rules = Arc::new(compiler.build());
    let Some(key) = new_handle() else { return -5; };
    let Ok(mut handles) = registry().lock() else { return -5; };
    handles.insert(key, rules);
    unsafe { *out_handle = key as *mut c_void; }
    0
}

/// Scan with an independent Scanner; a live handle may be shared by concurrent calls.
#[no_mangle]
pub unsafe extern "C" fn aegis_yara_scan(
    handle: *mut c_void, data: *const u8, data_len: usize,
    timeout_ms: u64, matched: *mut bool,
) -> i32 {
    if matched.is_null() { return -1; }
    unsafe { *matched = false; }
    let Some(key) = handle_key(handle) else { return -1; };
    if (data.is_null() && data_len != 0) || data_len > MAX_SCAN_BYTES
        || timeout_ms == 0 || timeout_ms > MAX_TIMEOUT_MS { return -1; }
    let rules = {
        let Ok(handles) = registry().lock() else { return -5; };
        let Some(rules) = handles.get(&key) else { return -4; };
        Arc::clone(rules)
    };
    let bytes: &[u8] = if data_len == 0 { &[] } else {
        unsafe { slice::from_raw_parts(data, data_len) }
    };
    let _guard = ScannerGuard::new();
    let mut scanner = Scanner::new(&rules);
    scanner.set_timeout(Duration::from_millis(timeout_ms));
    match scanner.scan(bytes) {
        Ok(results) => { unsafe { *matched = results.matching_rules().next().is_some(); } 0 }
        Err(error) => {
            if error.to_string().to_ascii_lowercase().contains("timeout") { -2 } else { -3 }
        }
    }
}

/// Unregister a token; already-admitted scans retain their Arc and finish safely.
#[no_mangle]
pub unsafe extern "C" fn aegis_yara_rules_destroy(handle: *mut c_void) -> i32 {
    let Some(key) = handle_key(handle) else { return -1; };
    let Ok(mut handles) = registry().lock() else { return -5; };
    if handles.remove(&key).is_some() { 0 } else { -4 }
}
#[no_mangle]
pub extern "C" fn aegis_yara_live_rules() -> usize {
    registry().lock().map(|handles| handles.len()).unwrap_or(0)
}
#[no_mangle]
pub extern "C" fn aegis_yara_live_scanners() -> usize {
    LIVE_SCANNERS.load(Ordering::SeqCst)
}
