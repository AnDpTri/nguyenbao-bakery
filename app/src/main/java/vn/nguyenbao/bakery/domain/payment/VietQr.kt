package vn.nguyenbao.bakery.domain.payment

/**
 * Chuỗi mã QR chuyển khoản theo chuẩn VietQR (EMVCo của NAPAS), mọi app ngân hàng Việt Nam quét được.
 * Tạo hoàn toàn trong máy, không gọi dịch vụ ngoài. Có số tiền và nội dung để khách khỏi gõ tay.
 */
object VietQr {
    fun payload(bankBin: String, account: String, amount: Long, info: String): String {
        val merchant = tlv("00", "A000000727") + tlv("01", tlv("00", bankBin) + tlv("01", account)) + tlv("02", "QRIBFTTA")
        val body = tlv("00", "01") +
            tlv("01", if (amount > 0) "12" else "11") +   // 12: mã dùng một lần có số tiền, 11: mã tĩnh
            tlv("38", merchant) +
            tlv("53", "704") +                              // VND
            (if (amount > 0) tlv("54", amount.toString()) else "") +
            tlv("58", "VN") +
            (if (info.isNotBlank()) tlv("62", tlv("08", clean(info))) else "")
        val withCrcTag = body + "6304"
        return withCrcTag + crc16(withCrcTag)
    }

    /** Nội dung chuyển khoản: bỏ dấu và ký tự lạ để mọi ngân hàng nhận được, tối đa 25 ký tự */
    fun clean(s: String): String = plain(s).take(25)
    fun plain(s: String): String = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").replace('đ', 'd').replace('Đ', 'D')
        .replace(Regex("[^A-Za-z0-9 ]"), "").trim()

    private fun tlv(tag: String, value: String) = tag + value.length.toString().padStart(2, '0') + value

    /** CRC-16/CCITT-FALSE (đa thức 0x1021, khởi tạo 0xFFFF), 4 ký tự hex in hoa */
    fun crc16(s: String): String {
        var crc = 0xFFFF
        for (b in s.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1 }
            crc = crc and 0xFFFF
        }
        return crc.toString(16).uppercase().padStart(4, '0')
    }
}
