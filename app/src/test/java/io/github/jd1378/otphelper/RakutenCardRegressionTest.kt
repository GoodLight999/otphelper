package io.github.jd1378.otphelper

import io.github.jd1378.otphelper.utils.CodeExtractor
import io.github.jd1378.otphelper.utils.CodeExtractorDefaults
import io.github.jd1378.otphelper.utils.NotificationCodeSelector
import io.github.jd1378.otphelper.utils.RAKUTEN_CARD_PHRASE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RakutenCardRegressionTest {
  private val extractor = CodeExtractor()

  @Test
  fun issuerAmountAndPhoneAreNotTheCode() {
    val text = "【楽天カード】金額522JPY、入力内容は12345678 。不審な場合はTEL:0570-00-0000 へご連絡下さい。"
    assertEquals("12345678", extractor.getCode(text))
    assertEquals("12345678", NotificationCodeSelector.selectCode(text, extractor))
  }

  @Test
  fun decimalAmountAndFullWidthSpacesAreSupported() {
    assertEquals("87654321", extractor.getCode("【楽天カード】 金額 1,234.50 JPY、入力内容は　87654321。"))
  }

  @Test
  fun genericInputContentsAndWrongProviderAreNotCodes() {
    assertNull(extractor.getCode("入力内容は12345678。"))
    assertNull(extractor.getCode("【他社カード】金額522JPY、入力内容は12345678。"))
    assertNull(extractor.getCode("【楽天カード】入力内容は12345678。"))
    assertNull(extractor.getCode("【楽天カード】金額522JPY、入力内容は1234567。"))
    assertNull(extractor.getCode("【楽天カード】金額522JPY、入力内容は123456789。"))
  }

  @Test
  fun explicitRemovalOfIssuerPhraseIsRespected() {
    val custom = CodeExtractor(sensitivePhrases = CodeExtractorDefaults.sensitivePhrases.filterNot { it == RAKUTEN_CARD_PHRASE })
    assertNull(custom.getCode("【楽天カード】金額522JPY、入力内容は12345678。"))
  }

  @Test
  fun emailCleanupRetainsRealVerificationCode() {
    assertEquals("123456", extractor.getCode("Your verification code for first.last1234@example.com is 123456"))
    assertEquals("123456", NotificationCodeSelector.selectCode("Your verification code\nsomeone42@example.com\nUse 123456 to verify your account.", extractor))
  }
}
