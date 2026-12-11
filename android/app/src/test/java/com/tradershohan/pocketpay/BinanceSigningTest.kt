package com.tradershohan.pocketpay
import org.junit.Test
import org.junit.Assert.*
class BinanceSigningTest {
    @Test fun signsExactJsonAndNewlines() {
        assertEquals("9FE60220B92D450F6FF9A7ED37E57E0FF696E38966B4DFF129C2D660A81FA546B29CB3F9D99CEAF1D694FB418A765484D54CC24471377431A34F913177D3964D",BinanceSigning.pay("test-secret","1700000000000","test-nonce","{\"amount\":0.1,\"currency\":\"USDT\"}"))
    }
    @Test fun usesOnlyDirectBinanceHost() {
        assertEquals("https://bpay.binanceapi.com/binancepay/openapi/user/c2c/parseQr",
            BinanceSigning.payUrl("/binancepay/openapi/user/c2c/parseQr"))
    }
    @Test fun rejectsArbitraryHosts() { assertThrows(IllegalArgumentException::class.java) { BinanceSigning.payUrl("https://example.org") } }
    @Test fun rejectsTraversal() { assertThrows(IllegalArgumentException::class.java) { BinanceSigning.payUrl("/binancepay/openapi/../balance") } }
}
