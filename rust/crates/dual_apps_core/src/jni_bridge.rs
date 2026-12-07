use jni::objects::{JClass, JObjectArray, JString};
use jni::sys::{jlong, jobjectArray, jstring};
use jni::JNIEnv;

use crate::parser;
use crate::shell;

fn to_jobject_array<'local>(
    env: &mut JNIEnv<'local>,
    items: &[String],
) -> jobjectArray {
    let string_class = match env.find_class("java/lang/String") {
        Ok(c) => c,
        Err(_) => return std::ptr::null_mut(),
    };
    let empty = match env.new_string("") {
        Ok(s) => s,
        Err(_) => return std::ptr::null_mut(),
    };
    let array: JObjectArray = match env.new_object_array(items.len() as i32, string_class, empty) {
        Ok(a) => a,
        Err(_) => return std::ptr::null_mut(),
    };
    for (idx, item) in items.iter().enumerate() {
        if let Ok(js) = env.new_string(item) {
            let _ = env.set_object_array_element(&array, idx as i32, js);
        }
    }
    array.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_creator54_dualapps_hybrid_nativecore_RustCore_parseUsers<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    raw: JString<'local>,
) -> jobjectArray {
    let input: String = match env.get_string(&raw) {
        Ok(s) => s.into(),
        Err(_) => return to_jobject_array(&mut env, &[]),
    };
    let packed: Vec<String> = parser::parse_users(&input)
        .into_iter()
        .map(|u| {
            let running = if u.is_running { '1' } else { '0' };
            format!("{}|{}|{}|{}", u.id, u.name, u.flags, running)
        })
        .collect();
    to_jobject_array(&mut env, &packed)
}

#[no_mangle]
pub extern "system" fn Java_com_creator54_dualapps_hybrid_nativecore_RustCore_parsePackageLines<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    raw: JString<'local>,
) -> jobjectArray {
    let input: String = match env.get_string(&raw) {
        Ok(s) => s.into(),
        Err(_) => return to_jobject_array(&mut env, &[]),
    };
    let items = parser::parse_package_lines(&input);
    to_jobject_array(&mut env, &items)
}

#[no_mangle]
pub extern "system" fn Java_com_creator54_dualapps_hybrid_nativecore_RustCore_parseSessionId<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    raw: JString<'local>,
) -> jstring {
    let input: String = match env.get_string(&raw) {
        Ok(s) => s.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    match parser::parse_session_id(&input) {
        Some(id) => env
            .new_string(id)
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_creator54_dualapps_hybrid_nativecore_RustCore_formatBytes<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    bytes: jlong,
) -> jstring {
    let safe_bytes = if bytes < 0 { 0 } else { bytes as u64 };
    let formatted = parser::format_bytes(safe_bytes);
    env.new_string(formatted)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_creator54_dualapps_hybrid_nativecore_RustCore_shellQuote<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    input: JString<'local>,
) -> jstring {
    let s: String = match env.get_string(&input) {
        Ok(val) => val.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let quoted = shell::shell_quote(&s);
    env.new_string(quoted)
        .map(|js| js.into_raw())
        .unwrap_or(std::ptr::null_mut())
}
