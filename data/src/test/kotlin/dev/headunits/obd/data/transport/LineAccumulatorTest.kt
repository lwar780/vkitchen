package dev.headunits.obd.data.transport

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LineAccumulatorTest {
    @Test
    fun `splits multiple lines and keeps a partial tail`() {
        val acc = LineAccumulator()
        assertThat(acc.append("VK1|1|1|speed=42\r\nVK1|2|2|speed=4")).containsExactly("VK1|1|1|speed=42")
        assertThat(acc.append("3\n")).containsExactly("VK1|2|2|speed=43")
    }

    @Test
    fun `ignores empty lines`() {
        val acc = LineAccumulator()
        assertThat(acc.append("\n\nVK1|x\n\n")).containsExactly("VK1|x")
    }

    @Test
    fun `clear drops the partial buffer`() {
        val acc = LineAccumulator()
        acc.append("partial")
        acc.clear()
        assertThat(acc.append("complete\n")).containsExactly("complete")
    }
}
