package io.github.jd1378.otphelper

import io.github.jd1378.otphelper.utils.CodeExtractor
import io.github.jd1378.otphelper.utils.NotificationCodeSelector
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs `fork_detection_corpus.tsv` through the same line-local selector used for notifications. */
class ForkDetectionCorpusTest {
  private val extractor = CodeExtractor()

  @Test
  fun corpusMatchesExpectedCodes() {
    val stream = javaClass.classLoader!!.getResourceAsStream("fork_detection_corpus.tsv")
    val cases =
        stream.bufferedReader(Charsets.UTF_8).readLines().filter {
          it.isNotBlank() && !it.startsWith("#")
        }
    assertTrue("corpus must not be empty", cases.size > 50)

    val failures =
        cases.mapNotNull { line ->
          val parts = line.split('\t', limit = 2)
          require(parts.size == 2) { "malformed corpus line: $line" }
          val expected = parts[0].takeUnless { it == "-" }
          val message = parts[1].replace("\\n", "\n")
          val actual = NotificationCodeSelector.selectCode(message, extractor)
          if (actual == expected) null else "expected=${expected ?: "none"} actual=${actual ?: "none"} | ${parts[1]}"
        }

    assertTrue(failures.joinToString(separator = "\n", prefix = "\n"), failures.isEmpty())
  }
}
