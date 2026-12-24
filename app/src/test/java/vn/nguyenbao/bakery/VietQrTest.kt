package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.domain.payment.VietQr

class VietQrTest {
    @Test fun crcMatchesStandardCheckValue() {
        // Giá trị kiểm tra chuẩn của CRC-16/CCITT-FALSE cho chuỗi "123456789"
        assertEquals("29B1", VietQr.crc16("123456789"))
    }

    @Test fun payloadHasBankAmountAndValidCrc() {
        val p = VietQr.payload("970436", "0123456789", 96_000, "Coc đơn DH1033")
        assertTrue(p.startsWith("000201010212"))
        assertTrue(p.contains("0006970436"))
        assertTrue(p.contains("01100123456789"))
        assertTrue(p.contains("540596000"))
        assertTrue(p.contains("Coc don DH1033"))
        assertEquals(VietQr.crc16(p.dropLast(4)), p.takeLast(4))
    }

    @Test fun cleanRemovesAccents() {
        assertEquals("Coc don DH1033", VietQr.clean("Cọc đơn #DH1033"))
    }
}
