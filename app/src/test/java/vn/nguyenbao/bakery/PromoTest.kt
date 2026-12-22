package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.domain.model.PromoProfile
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.ReferralCredit
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.VoucherKind
import java.time.LocalDate

class PromoTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test fun percentVoucherIsCapped() {
        val v = Voucher("A", "", "", VoucherKind.PERCENT, 10, maxOff = 30_000)
        assertEquals(25_000, Promos.voucherOff(v, 250_000, 20_000))
        assertEquals(30_000, Promos.voucherOff(v, 500_000, 0))
    }

    @Test fun minOrderBlocksVoucher() {
        val v = Voucher("B", "", "", VoucherKind.AMOUNT, 15_000, minOrder = 200_000)
        assertEquals(0, Promos.voucherOff(v, 150_000, 20_000))
        assertEquals(15_000, Promos.voucherOff(v, 200_000, 20_000))
    }

    @Test fun freeshipCoversShippingOnly() {
        val v = Voucher("C", "", "", VoucherKind.FREESHIP, minOrder = 300_000)
        assertEquals(20_000, Promos.voucherOff(v, 300_000, 20_000))
        assertEquals(0, Promos.voucherOff(v, 299_000, 20_000))
    }

    @Test fun earlyBirdNeeds48HoursAndCake() {
        val now = 0L
        val h = 3_600_000L
        assertEquals(12_500, Promos.earlyBirdOff(250_000, true, true, 48 * h, now))
        assertEquals(0, Promos.earlyBirdOff(250_000, true, true, 47 * h, now))
        assertEquals(0, Promos.earlyBirdOff(250_000, false, true, 72 * h, now))
        assertEquals(30_000, Promos.earlyBirdOff(1_000_000, true, true, 72 * h, now))
        assertEquals(0, Promos.earlyBirdOff(250_000, true, false, 72 * h, now))
    }

    @Test fun walletAddsStampBirthdayAndReferral() {
        val p = PromoProfile(birthday = "05/12", stampRewardsUsed = 0)
        val w = Promos.wallet(p, doneOrders = 13, credits = listOf(ReferralCredit("u2", "Lan")), today = today)
        assertEquals(2, w.count { it.source == "stamp" })
        assertTrue(w.any { it.source == "birthday" })
        assertTrue(w.any { it.source == "referral" })
        val used = Promos.wallet(p.copy(stampRewardsUsed = 2, birthdayUsedYear = 2026, referralRewardsUsed = setOf("u2")), 13,
            listOf(ReferralCredit("u2", "Lan")), today)
        assertTrue(used.none { it.source in setOf("stamp", "birthday", "referral") })
    }

    @Test fun adventAndReferralRules() {
        assertEquals(22, Promos.adventToday(today))
        assertEquals(0, Promos.adventToday(LocalDate.of(2026, 12, 25)))
        assertEquals("Quà đêm Giáng sinh", Promos.adventGift(24, 2026).title)
        assertTrue(Promos.isValidReferral(Promos.referralCode("MnUpf0AufmhO5oo1")))
        assertFalse(Promos.isValidReferral("ABC"))
        assertFalse(Promos.claimable(today, hasOrders = true).any { it.id == "FIRST10" })
    }
}
