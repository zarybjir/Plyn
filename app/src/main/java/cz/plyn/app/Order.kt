package cz.plyn.app

import java.math.BigDecimal

/** Nabídka pro jeden účet, produkt a směr. */
data class Offer(
    val period: String,          // "injection" nebo "withdrawal"
    val rate: BigDecimal?,       // dostupný výkon v kWh/d, u těžby záporný
    val price: BigDecimal?,      // CZK/MWh/d, pevná nebo minimální cena
    val priceReadOnly: Boolean,
    val rateCheck: Boolean,
    val precision: Int?,
)

/** Hodnoty k odeslání. U těžby je výkon záporný, stejně jako na webu NomSys. */
data class Order(val value: Long, val price: String, val dayCost: BigDecimal)

/** Vrátí objednávku, nebo vyhodí IllegalArgumentException s textem pro uživatele. */
fun buildOrder(offer: Offer, volumeText: String, priceText: String): Order {
    require(offer.period == "injection" || offer.period == "withdrawal") { "Neznámý směr." }
    val volume = volumeText.replace(" ", "").toLongOrNull()
    require(volume != null && volume > 0) { "Výkon musí být kladné celé číslo v kWh/d." }
    val max = offer.rate?.abs()
    if (offer.rateCheck && max != null) {
        require(BigDecimal.valueOf(volume) <= max) { "Výkon přesahuje dostupných ${max.toPlainString()} kWh/d." }
    }
    val price = if (offer.priceReadOnly) {
        requireNotNull(offer.price) { "Nabídka neobsahuje pevnou cenu." }
    } else {
        val entered = priceText.replace(" ", "").replace(",", ".").toBigDecimalOrNull()
        require(entered != null && entered.signum() >= 0) { "Zadejte nezápornou cenu." }
        require(offer.price == null || entered >= offer.price) { "Minimální cena je ${offer.price?.toPlainString()} CZK/MWh/d." }
        require(offer.precision == null || entered.stripTrailingZeros().scale() <= offer.precision) {
            "Cena smí mít nejvýše ${offer.precision} desetinných míst."
        }
        entered
    }
    val value = if (offer.period == "injection") volume else -volume
    val cost = price.multiply(BigDecimal.valueOf(volume)).movePointLeft(3)
    return Order(value, price.stripTrailingZeros().toPlainString(), cost)
}
