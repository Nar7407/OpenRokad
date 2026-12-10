package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Rokad Khata", appName)
  }

  @Test
  fun `talpati parser evaluates multi-piece wholesale quantities`() {
    val result = com.example.domain.util.TalpatiParser.parse("10+12.5+8")
    assertEquals(true, result.isValid)
    assertEquals(3, result.pieceCount)
    assertEquals(30.5, result.totalQty, 0.001)
  }
}
