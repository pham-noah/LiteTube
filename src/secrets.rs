//! Secrets at rest: the account's OAuth tokens and Google cookies live in the
//! local database, so on Windows they are encrypted with the current user's
//! DPAPI key — a copied database file is not a copied sign-in. Other platforms
//! rely on the profile folder's 0600 permissions (see `store::make_private`).
//!
//! Values written before this existed are plain JSON without the prefix and
//! still read; they are re-written encrypted the next time the account saves.

#[cfg(windows)]
mod imp {
    use windows::Win32::Foundation::{LocalFree, HLOCAL};
    use windows::Win32::Security::Cryptography::{
        CryptProtectData, CryptUnprotectData, CRYPT_INTEGER_BLOB, CRYPTPROTECT_UI_FORBIDDEN,
    };

    const PREFIX: &str = "dpapi1:";

    fn to_hex(bytes: &[u8]) -> String {
        let mut s = String::with_capacity(bytes.len() * 2);
        for b in bytes {
            s.push_str(&format!("{b:02x}"));
        }
        s
    }

    fn from_hex(s: &str) -> Option<Vec<u8>> {
        if s.len() % 2 != 0 {
            return None;
        }
        (0..s.len()).step_by(2).map(|i| u8::from_str_radix(&s[i..i + 2], 16).ok()).collect()
    }

    pub fn protect(plain: &str) -> String {
        if plain.is_empty() {
            return String::new();
        }
        let input = CRYPT_INTEGER_BLOB { cbData: plain.len() as u32, pbData: plain.as_ptr() as *mut u8 };
        let mut out = CRYPT_INTEGER_BLOB::default();
        let ok = unsafe {
            CryptProtectData(&input, windows::core::PCWSTR::null(), None, None, None, CRYPTPROTECT_UI_FORBIDDEN, &mut out)
        };
        if ok.is_err() || out.pbData.is_null() {
            return plain.to_string();
        }
        let bytes = unsafe { std::slice::from_raw_parts(out.pbData, out.cbData as usize) };
        let text = format!("{PREFIX}{}", to_hex(bytes));
        unsafe {
            LocalFree(Some(HLOCAL(out.pbData as *mut core::ffi::c_void)));
        }
        text
    }

    pub fn unprotect(stored: &str) -> String {
        let Some(rest) = stored.strip_prefix(PREFIX) else {
            // Stored before encryption existed: plain JSON.
            return stored.to_string();
        };
        let Some(mut bytes) = from_hex(rest) else {
            return String::new();
        };
        let input = CRYPT_INTEGER_BLOB { cbData: bytes.len() as u32, pbData: bytes.as_mut_ptr() };
        let mut out = CRYPT_INTEGER_BLOB::default();
        let ok = unsafe { CryptUnprotectData(&input, None, None, None, None, CRYPTPROTECT_UI_FORBIDDEN, &mut out) };
        if ok.is_err() || out.pbData.is_null() {
            return String::new();
        }
        let plain = unsafe { std::slice::from_raw_parts(out.pbData, out.cbData as usize).to_vec() };
        unsafe {
            LocalFree(Some(HLOCAL(out.pbData as *mut core::ffi::c_void)));
        }
        String::from_utf8(plain).unwrap_or_default()
    }
}

#[cfg(not(windows))]
mod imp {
    pub fn protect(plain: &str) -> String {
        plain.to_string()
    }

    pub fn unprotect(stored: &str) -> String {
        stored.to_string()
    }
}

pub use imp::{protect, unprotect};

#[cfg(test)]
mod tests {
    use super::{protect, unprotect};

    #[test]
    fn round_trip() {
        let token = r#"{"refresh_token":"abc123","access_token":"xyz"}"#;
        assert_eq!(unprotect(&protect(token)), token);
        assert_eq!(protect(""), "");
        assert_eq!(unprotect(""), "");
    }

    #[cfg(windows)]
    #[test]
    fn windows_encrypts_at_rest() {
        let token = "secret-refresh-token";
        let stored = protect(token);
        assert!(stored.starts_with("dpapi1:"));
        assert!(!stored.contains(token));
        assert_eq!(unprotect(&stored), token);
        // A value stored before encryption existed still reads.
        assert_eq!(unprotect(token), token);
    }
}
