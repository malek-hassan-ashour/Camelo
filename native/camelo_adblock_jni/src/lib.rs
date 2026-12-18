use adblock::Engine;
use adblock::FilterSet;
use adblock::lists::{FilterFormat, ParseOptions, RuleTypes};
use adblock::request::Request;
use jni::JNIEnv;
use jni::objects::{JByteArray, JClass, JObjectArray, JString};
use jni::sys::{jint, jlong};
use std::panic::{AssertUnwindSafe, catch_unwind};

pub const ENGINE_VERSION: &str = "adblock-rust 0.13.7";

// Bitmask result codes returned by nativeCheckRequest (zero allocation on hot path).
pub const DECISION_ERROR: i32 = -1;
pub const DECISION_ALLOW: i32 = 0;
pub const DECISION_BLOCK: i32 = 1;
pub const DECISION_IMPORTANT: i32 = 2;
pub const DECISION_EXCEPTION: i32 = 4;

fn build_engine_from_lists(lists: Vec<String>) -> Option<Engine> {
    if lists.is_empty() {
        return None;
    }
    let mut filter_set = FilterSet::new(false);
    let parse_opts = ParseOptions {
        format: FilterFormat::Standard,
        // Android WebView shouldInterceptRequest handles network requests only.
        rule_types: RuleTypes::NetworkOnly,
        ..ParseOptions::default()
    };
    let mut added_any = false;
    for list_text in lists {
        if !list_text.trim().is_empty() {
            filter_set.add_filter_list(list_text, parse_opts);
            added_any = true;
        }
    }
    if !added_any {
        return None;
    }
    Some(Engine::new_with_filter_set(filter_set))
}

fn build_engine_from_serialized(bytes: &[u8]) -> Option<Engine> {
    if bytes.is_empty() {
        return None;
    }
    let mut engine = Engine::default();
    engine.deserialize(bytes).ok()?;
    Some(engine)
}

fn evaluate_request(
    engine: &Engine,
    url: &str,
    source_url: &str,
    request_type: &str,
    method: &str,
) -> i32 {
    let request = match Request::new(url, source_url, request_type, method) {
        Ok(req) => req,
        Err(_) => return DECISION_ERROR,
    };
    let result = engine.check_network_request(&request);
    if result.should_block() {
        if result.important {
            DECISION_BLOCK | DECISION_IMPORTANT
        } else {
            DECISION_BLOCK
        }
    } else if result.exception.is_some() {
        DECISION_EXCEPTION
    } else {
        DECISION_ALLOW
    }
}

fn into_handle(engine: Engine) -> jlong {
    Box::into_raw(Box::new(engine)) as jlong
}

/// # Safety
/// Caller must ensure `handle` is either 0 or a valid pointer produced by `into_handle`
/// and that exclusive access is not violated (e.g., guarded by a read lock on the Kotlin side).
unsafe fn borrow_engine<'a>(handle: jlong) -> Option<&'a Engine> {
    if handle == 0 {
        None
    } else {
        unsafe { (handle as *const Engine).as_ref() }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_camelo_browser_privacy_brave_BraveAdblockNative_nativeVersion<'a>(
    env: JNIEnv<'a>,
    _class: JClass<'a>,
) -> JString<'a> {
    match catch_unwind(AssertUnwindSafe(|| env.new_string(ENGINE_VERSION))) {
        Ok(Ok(s)) => s,
        _ => JString::default(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_camelo_browser_privacy_brave_BraveAdblockNative_nativeCreateFromLists(
    mut env: JNIEnv,
    _class: JClass,
    filter_lists: JObjectArray,
) -> jlong {
    let result = catch_unwind(AssertUnwindSafe(|| {
        if filter_lists.is_null() {
            return 0 as jlong;
        }
        let len = match env.get_array_length(&filter_lists) {
            Ok(l) if l > 0 => l,
            _ => return 0 as jlong,
        };
        let mut lists = Vec::with_capacity(len as usize);
        for i in 0..len {
            let elem = match env.get_object_array_element(&filter_lists, i) {
                Ok(obj) => obj,
                Err(_) => continue,
            };
            if elem.is_null() {
                continue;
            }
            let jstr = JString::from(elem);
            if let Ok(java_str) = env.get_string(&jstr) {
                let s: String = java_str.into();
                if !s.trim().is_empty() {
                    lists.push(s);
                }
            }
        }
        build_engine_from_lists(lists)
            .map(into_handle)
            .unwrap_or(0)
    }));
    result.unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_camelo_browser_privacy_brave_BraveAdblockNative_nativeCreateFromSerialized(
    env: JNIEnv,
    _class: JClass,
    serialized: JByteArray,
) -> jlong {
    let result = catch_unwind(AssertUnwindSafe(|| {
        if serialized.is_null() {
            return 0 as jlong;
        }
        let bytes = match env.convert_byte_array(&serialized) {
            Ok(b) => b,
            Err(_) => return 0 as jlong,
        };
        build_engine_from_serialized(&bytes)
            .map(into_handle)
            .unwrap_or(0)
    }));
    result.unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_camelo_browser_privacy_brave_BraveAdblockNative_nativeSerialize<'a>(
    env: JNIEnv<'a>,
    _class: JClass<'a>,
    handle: jlong,
) -> JByteArray<'a> {
    let result = catch_unwind(AssertUnwindSafe(|| {
        let engine = match unsafe { borrow_engine(handle) } {
            Some(e) => e,
            None => return JByteArray::default(),
        };
        let bytes = engine.serialize();
        env.byte_array_from_slice(&bytes)
            .unwrap_or_else(|_| JByteArray::default())
    }));
    result.unwrap_or_else(|_| JByteArray::default())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_camelo_browser_privacy_brave_BraveAdblockNative_nativeCheckRequest(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    url: JString,
    source_url: JString,
    request_type: JString,
    method: JString,
) -> jint {
    let result = catch_unwind(AssertUnwindSafe(|| {
        let engine = match unsafe { borrow_engine(handle) } {
            Some(e) => e,
            None => return DECISION_ERROR,
        };
        let url_str: String = match env.get_string(&url) {
            Ok(s) => s.into(),
            Err(_) => return DECISION_ERROR,
        };
        let source_str: String = match env.get_string(&source_url) {
            Ok(s) => s.into(),
            Err(_) => String::new(),
        };
        let type_str: String = match env.get_string(&request_type) {
            Ok(s) => s.into(),
            Err(_) => String::from("other"),
        };
        let method_str: String = match env.get_string(&method) {
            Ok(s) => s.into(),
            Err(_) => String::from("GET"),
        };
        evaluate_request(engine, &url_str, &source_str, &type_str, &method_str)
    }));
    result.unwrap_or(DECISION_ERROR)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_camelo_browser_privacy_brave_BraveAdblockNative_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    let _ = catch_unwind(AssertUnwindSafe(|| {
        if handle != 0 {
            unsafe {
                drop(Box::from_raw(handle as *mut Engine));
            }
        }
    }));
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Arc;
    use std::thread;

    const SAMPLE_RULES: &str = "\
[Adblock Plus 2.0]
! Controlled PoC fixture
||ads.example-adnet.test^$third-party
||tracker.metrics.test^
@@||allowed.example-adnet.test^$third-party
||critical-block.test^$important
@@||critical-block.test^
||example.com/ad-banner.js
";

    #[test]
    fn engine_is_send_and_sync() {
        fn assert_send_sync<T: Send + Sync>() {}
        assert_send_sync::<Engine>();
    }

    #[test]
    fn blocks_third_party_ad_and_allows_first_party_and_normal() {
        let engine = build_engine_from_lists(vec![SAMPLE_RULES.to_string()]).expect("engine");
        assert_eq!(
            evaluate_request(
                &engine,
                "https://ads.example-adnet.test/banner.js",
                "https://news.example.org/article",
                "script",
                "GET",
            ),
            DECISION_BLOCK
        );
        assert_eq!(
            evaluate_request(
                &engine,
                "https://ads.example-adnet.test/banner.js",
                "https://ads.example-adnet.test/page",
                "script",
                "GET",
            ),
            DECISION_ALLOW
        );
        assert_eq!(
            evaluate_request(
                &engine,
                "https://cdn.example.org/app.js",
                "https://news.example.org/article",
                "script",
                "GET",
            ),
            DECISION_ALLOW
        );
    }

    #[test]
    fn respects_exception_and_important_rules() {
        let engine = build_engine_from_lists(vec![SAMPLE_RULES.to_string()]).expect("engine");
        assert_eq!(
            evaluate_request(
                &engine,
                "https://allowed.example-adnet.test/ok.js",
                "https://news.example.org/article",
                "script",
                "GET",
            ),
            DECISION_ALLOW
        );
        assert_eq!(
            evaluate_request(
                &engine,
                "https://critical-block.test/script.js",
                "https://news.example.org/article",
                "script",
                "GET",
            ),
            DECISION_BLOCK | DECISION_IMPORTANT
        );
    }

    #[test]
    fn serialize_deserialize_round_trip_and_rejects_corrupt_data() {
        let engine = build_engine_from_lists(vec![SAMPLE_RULES.to_string()]).expect("engine");
        let serialized = engine.serialize();
        assert!(!serialized.is_empty());

        let restored = build_engine_from_serialized(&serialized).expect("restored engine");
        assert_eq!(
            evaluate_request(
                &restored,
                "https://tracker.metrics.test/collect",
                "https://news.example.org/",
                "xmlhttprequest",
                "POST",
            ),
            DECISION_BLOCK
        );

        assert!(build_engine_from_serialized(b"corrupt-data-not-flatbuffer").is_none());
        assert!(build_engine_from_serialized(&[]).is_none());
    }

    #[test]
    fn concurrent_evaluation_is_safe() {
        let engine = Arc::new(build_engine_from_lists(vec![SAMPLE_RULES.to_string()]).expect("engine"));
        thread::scope(|scope| {
            for t in 0..8 {
                let eng = Arc::clone(&engine);
                scope.spawn(move || {
                    for i in 0..200 {
                        let decision = if (t + i) % 2 == 0 {
                            evaluate_request(
                                &eng,
                                "https://ads.example-adnet.test/slot.js",
                                "https://site.example.org/",
                                "script",
                                "GET",
                            )
                        } else {
                            evaluate_request(
                                &eng,
                                "https://static.example.org/main.css",
                                "https://site.example.org/",
                                "stylesheet",
                                "GET",
                            )
                        };
                        if (t + i) % 2 == 0 {
                            assert_eq!(decision, DECISION_BLOCK);
                        } else {
                            assert_eq!(decision, DECISION_ALLOW);
                        }
                    }
                });
            }
        });
    }

    #[test]
    fn handle_destroy_and_reinit_works() {
        let handle = into_handle(build_engine_from_lists(vec![SAMPLE_RULES.to_string()]).expect("engine"));
        assert_ne!(handle, 0);
        unsafe {
            assert_eq!(
                evaluate_request(
                    borrow_engine(handle).unwrap(),
                    "https://example.com/ad-banner.js",
                    "https://example.com/",
                    "script",
                    "GET",
                ),
                DECISION_BLOCK
            );
            drop(Box::from_raw(handle as *mut Engine));
        }

        let handle2 = into_handle(build_engine_from_lists(vec![SAMPLE_RULES.to_string()]).expect("engine2"));
        assert_ne!(handle2, 0);
        unsafe {
            drop(Box::from_raw(handle2 as *mut Engine));
        }
    }
}
