package io.github.jd1378.otphelper.utils

import io.github.jd1378.otphelper.UserSettings

/**
 * Versioned migration for persisted phrase lists.
 *
 * Phrase lists are user-editable, so a migration must never append new defaults blindly. We only
 * replace a list when it is byte-for-byte equal to a known historical default list. Any edit,
 * deletion, reordering, import, or custom-only list is treated as intentional user configuration.
 *
 * Version 3 adds one narrow exception: phrases that first shipped in version 2 never existed in any
 * earlier default, so their absence from a customized list cannot be a deliberate removal. They are
 * inserted into customized lists that still share at least one entry with a historical default
 * profile. Empty and custom-only lists stay untouched, and a later removal is respected because the
 * stored version is then current.
 */
object PhraseDefaultsMigrator {
  const val CURRENT_VERSION = 3

  internal val legacySensitiveV1205 =
      listOf(
          "code",
          "One[-\\s]Time[-\\s]Password",
          "کد",
          "رمز",
          "\\bOTP\\W",
          "\\b2FA\\W",
          "Einmalkennwort",
          "contraseña",
          "c[oó]digo",
          "clave",
          "\\bel siguiente PIN\\W",
          "验证码",
          "校验码",
          "識別碼",
          "認證",
          "驗證",
          "код",
          "סיסמ",
          "\\bהקוד\\W",
          "\\bקוד\\W",
          "\\bKodu\\W",
          "\\bKodunuz\\W",
          "\\b[sş]ifre:\\W",
          "\\bKodi\\W",
          "\\bKods\\W",
          "\\b(?:m|sms)?TAN\\W",
          "\\bcodice\\W",
          "コード",
          "パスワード",
          "認証番号",
          "ワンタイム",
          "\\bvahvistuskoodi",
          "\\bkertakäyttökoodisi\\W",
          "\\bkod\\W",
          "\\bautoryzacji\\W",
          "Parol\\s+dlya\\s+podtverzhdeniya",
          "\\bпароль\\W",
          "인증번호",
      )

  // Upstream 1.20.6 fixed Unicode boundaries and added Persian confirmation-ID wording. Supporting
  // this exact snapshot makes the fork migration robust even for users who imported upstream
  // defaults before installing the fork.
  internal val legacySensitiveV1206 =
      listOf(
          "code",
          "One[-\\s]Time[-\\s]Password",
          "کد",
          "رمز",
          "شناسه\\s+تا[یي][یي]د",
          "\\bOTP\\W",
          "\\b2FA\\W",
          "Einmalkennwort",
          "contraseña",
          "c[oó]digo",
          "clave",
          "\\bel siguiente PIN\\W",
          "验证码",
          "校验码",
          "識別碼",
          "認證",
          "驗證",
          "код",
          "סיסמ",
          "(?<![\\p{L}\\p{N}_])הקוד(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])קוד(?![\\p{L}\\p{N}_])",
          "\\bKodu\\W",
          "\\bKodunuz\\W",
          "\\b[sş]ifre:\\W",
          "\\bKodi\\W",
          "\\bKods\\W",
          "\\b(?:m|sms)?TAN\\W",
          "\\bcodice\\W",
          "コード",
          "パスワード",
          "認証番号",
          "ワンタイム",
          "\\bvahvistuskoodi",
          "\\bkertakäyttökoodisi\\W",
          "\\bkod\\W",
          "\\bautoryzacji\\W",
          "Parol\\s+dlya\\s+podtverzhdeniya",
          "(?<![\\p{L}\\p{N}_])пароль(?![\\p{L}\\p{N}_])",
          "인증번호",
      )

  internal val legacyIgnoredV1205 =
      listOf(
          "تخفیف",
          "takhfif",
          "off",
          "اشتباه وارد شده",
          "RatingCode",
          "vscode",
          "versionCode",
          "unicode",
          "discount code",
          "fancode",
          "encode",
          "decode",
          "barcode",
          "codex",
      )

  internal val legacyIgnoredV1206 =
      listOf(
          "تخفیف",
          "تخفیفات",
          "تخفیفها",
          "takhfif",
          "off",
          "اشتباه وارد شده",
          "RatingCode",
          "vscode",
          "versionCode",
          "unicode",
          "discount code",
          "fancode",
          "encode",
          "decode",
          "barcode",
          "codex",
      )

  internal val legacyCleanup =
      listOf(
          "[a-zA-Z0-9][a-zA-Z0-9-]{0,61}\\.[a-zA-Z]{2,}(?:[.a-zA-Z]{0,3}(?=\\s+)|)",
          "['\"]",
          "Endziffer-\\d+",
          "Ending \\d+",
          "<#>",
          "share OTP",
      )

  // Exact untouched fork v1 and upstream v1.20.7 defaults. Keep these snapshots immutable.
  internal val legacySensitiveForkV1 =
      listOf(
          // High-confidence English authentication contexts. These intentionally precede the
          // generic `code` fallback so candidate ranking gets the longest/strongest phrase.
          "(?<![\\p{L}\\p{N}_])(?:one[-\\s]?time|single[-\\s]?use|temporary)\\s+(?:password|passcode|code|PIN)(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])(?:verification|security|confirmation|authentication|authorization|login|sign[-\\s]?in|access)\\s+(?:code|passcode|PIN)(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])(?:your|the)\\s+(?:verification\\s+)?(?:code|passcode|PIN)(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])passcode(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])MFA(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])code(?![\\p{L}\\p{N}_])",
          "One[-\\s]Time[-\\s]Password",
          "کد",
          "رمز",
          "شناسه\\s+تا[یي][یي]د", // "confirmation id" in persian; upstream 1.20.6
          "\\bOTP\\W",
          "\\b2FA\\W",
          "Einmalkennwort",
          "Best[aä]tigungscode",
          "contraseña",
          "c[oó]digo",
          "clave",
          "\\bel siguiente PIN\\W", // spanish
          "验证码",
          "校验码",
          "識別碼",
          "認證",
          "驗證",
          "код",
          "סיסמ",
          "(?<![\\p{L}\\p{N}_])הקוד(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])קוד(?![\\p{L}\\p{N}_])",
          "\\bKodu\\W", // "code" in turkish
          "\\bKodunuz\\W", // "your code" in turkish
          "\\b[sş]ifre:\\W", // "password" in turkish
          "(?<![\\p{L}\\p{N}_])[sş]ifreniz(?![\\p{L}\\p{N}_])", // "your password" in turkish; upstream main
          "\\bKodi\\W",
          "\\bKods\\W",
          "\\b(?:m|sms)?TAN\\W",
          "\\bcodice\\W", // "code" in italian
          // High-confidence Japanese contexts from the precision-first profile. Whitespace covers
          // both ASCII and full-width Japanese spaces.
          "(?:あなた|お客様|ご本人)の[\\s　]*(?:認証[\\s　]*)?(?:コード|パスコード)",
          "(?:あなた|お客様|ご本人)の[\\s　]*認証[\\s　]*番号",
          "(?:ワンタイム|一時|使い捨て)[\\s　]*(?:認証[\\s　]*)?(?:コード|パスワード|パスコード|暗証番号|キー)",
          "認証[\\s　]*(?:コード|番号|パスコード|キー)",
          "確認[\\s　]*(?:コード|パスコード|キー)",
          "(?:本人確認|追加認証|二段階認証|2段階認証|多要素認証|ログイン|サインイン|セキュリティ|アクセス|確認用|認証用)[\\s　]*(?:コード|番号|パスコード|キー)",
          "(?:以下|下記|次|こちら)の[\\s　]*(?:認証[\\s　]*)?(?:コード|番号|パスコード)",
          "(?:コード|番号)[\\s　]*を[\\s　]*(?:入力|ご入力|使用)(?:してください|下さい)?",
          "(?:ワンタイム|認証|確認|ログイン)[\\s　]*PIN",
          "\\bPIN\\b(?=[\\s　]*(?:は|:|：|=|is\\b))",
          "認証(?:用)?コード",
          "確認コード",
          "検証コード",
          "セキュリティコード",
          "ログインコード",
          "本人確認(?:用)?コード",
          "ワンタイム(?:パス)?コード",
          "コード", // generic Japanese fallback; guarded by local non-OTP context checks below
          "パスワード", // generic Japanese fallback; preserves 3-D Secure style messages
          "認証番号",
          "ワンタイム",
          "\\bvahvistuskoodi", // "confirmation code" in finnish
          "\\bkertakäyttökoodisi\\W", // "your single-use code" in finnish
          "\\bkod\\W", // PL
          "\\bautoryzacji\\W", // PL
          "Parol\\s+dlya\\s+podtverzhdeniya", // russian
          "(?<![\\p{L}\\p{N}_])пароль(?![\\p{L}\\p{N}_])", // russian; Unicode-aware upstream boundary
          "인증번호", // "authentication number" in korean
      )

  internal val legacySensitiveV1207 =
      listOf(
          "code",
          "One[-\\s]Time[-\\s]Password",
          "کد",
          "رمز",
          "شناسه\\s+تا[یي][یي]د", // "confirmation id" in persian
          "\\bOTP\\W",
          "\\b2FA\\W",
          "Einmalkennwort",
          "contraseña",
          "c[oó]digo",
          "clave",
          "\\bel siguiente PIN\\W", // spanish
          "验证码",
          "校验码",
          "識別碼",
          "認證",
          "驗證",
          "код",
          "סיסמ",
          "(?<![\\p{L}\\p{N}_])הקוד(?![\\p{L}\\p{N}_])",
          "(?<![\\p{L}\\p{N}_])קוד(?![\\p{L}\\p{N}_])",
          "\\bKodu\\W", // "code" in turkish
          "\\bKodunuz\\W", // "your code" in turkish
          "\\b[sş]ifre:\\W", // "password" in turkish
          "\\b[sş]ifreniz(?=\\W)", // "your password" in turkish
          "\\bKodi\\W",
          "\\bKods\\W",
          "\\b(?:m|sms)?TAN\\W",
          "\\bcodice\\W", // "code" in italian
          "コード", // "code" in japanese
          "パスワード", // "password" in japanese
          "認証番号", // "authentication number" in japanese
          "ワンタイム", // "one time" in japanese
          "\\bvahvistuskoodi", // "confirmation code" in finnish
          "\\bkertakäyttökoodisi\\W", // "your single-use code" in finnish
          "\\bkod\\W", // PL
          "\\bautoryzacji\\W", // PL
          "Parol\\s+dlya\\s+podtverzhdeniya", // russian
          "(?<![\\p{L}\\p{N}_])пароль(?![\\p{L}\\p{N}_])", // russian
          "인증번호", // "authentication number" in korean
      )

  internal val legacyCleanupV1207 =
      listOf(
          // before simpleDomainRegex, otherwise it only removes part of an address like
          // first.last1234@example.com and the leftover digits can be detected as the code.
          // the lookbehind keeps matching linear: without it, a long run of letters with no
          // "@" is rescanned from every position.
          "(?<![a-zA-Z0-9._%+-])[a-zA-Z0-9._%+-]+@[a-zA-Z0-9-]+(?:\\.[a-zA-Z0-9-]+)+", // simpleEmailRegex
          "[a-zA-Z0-9][a-zA-Z0-9-]{0,61}\\.[a-zA-Z]{2,}(?:[.a-zA-Z]{0,3}(?=\\s+)|)", // simpleDomainRegex
          "['\"]",
          "Endziffer-\\d+",
          "Ending \\d+",
          "<#>",
          "share OTP",
      )

  // Phrases first shipped with phrase-default version 2. Both belong at the front: the issuer phrase
  // is checked by exact value, and email cleanup must run before the domain cleanup alternative.
  internal val sensitiveIntroducedInV2 = listOf(RAKUTEN_CARD_PHRASE)
  internal val cleanupIntroducedInV2 = listOf(EMAIL_CLEANUP_PHRASE)

  private val historicalSensitive by lazy {
    (legacySensitiveV1205 + legacySensitiveV1206 + legacySensitiveForkV1 + legacySensitiveV1207)
        .toSet()
  }
  private val historicalCleanup by lazy { (legacyCleanup + legacyCleanupV1207).toSet() - EMAIL_CLEANUP_PHRASE }

  private fun insertMissing(
      current: List<String>,
      additions: List<String>,
      historicalDefaults: Set<String>,
  ): List<String> {
    if (current.none { it in historicalDefaults }) return current
    val missing = additions.filterNot { it in current }
    return if (missing.isEmpty()) current else missing + current
  }

  fun migrate(settings: UserSettings): UserSettings {
    if (settings.phraseDefaultsVersion >= CURRENT_VERSION) return settings

    val sensitive =
        when (settings.sensitivePhrasesList) {
          legacySensitiveV1205, legacySensitiveV1206, legacySensitiveForkV1, legacySensitiveV1207 ->
              CodeExtractorDefaults.sensitivePhrases
          else -> settings.sensitivePhrasesList
        }
    val ignored =
        when (settings.ignoredPhrasesList) {
          legacyIgnoredV1205, legacyIgnoredV1206 -> CodeExtractorDefaults.ignoredPhrases
          else -> settings.ignoredPhrasesList
        }
    val cleanup =
        if (settings.cleanupPhrasesList == legacyCleanup ||
            settings.cleanupPhrasesList == legacyCleanupV1207) {
          CodeExtractorDefaults.cleanupPhrases
        } else {
          settings.cleanupPhrasesList
        }

    val customizedSensitive =
        if (sensitive === settings.sensitivePhrasesList)
            insertMissing(sensitive, sensitiveIntroducedInV2, historicalSensitive)
        else sensitive
    val customizedCleanup =
        if (cleanup === settings.cleanupPhrasesList)
            insertMissing(cleanup, cleanupIntroducedInV2, historicalCleanup)
        else cleanup

    return settings
        .toBuilder()
        .clearSensitivePhrases()
        .addAllSensitivePhrases(customizedSensitive)
        .clearIgnoredPhrases()
        .addAllIgnoredPhrases(ignored)
        .clearCleanupPhrases()
        .addAllCleanupPhrases(customizedCleanup)
        .setPhraseDefaultsVersion(CURRENT_VERSION)
        .build()
  }
}
