package com.hv.pocket.core.hv

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.itemPriceDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_item_prices")

/**
 * One reference price per item name (Credits per unit), mirroring HV Utils `$price`.
 *
 * Prices are recorded manually or copied from the market (bid / ask) and are used
 * everywhere a value estimate is needed: battle loot summary, inventory value,
 * armory salvage/sell estimates, monster lab costs, etc.
 *
 * Keys are always the ORIGINAL English item names as shown by HentaiVerse.
 */
@Serializable
data class ItemPriceSnapshot(
    val prices: Map<String, Double> = emptyMap(),
    /** Last market quote seen for each item (not necessarily the reference price). */
    val marketQuotes: Map<String, MarketQuote> = emptyMap(),
    val updatedAtMillis: Long = 0L,
)

@Serializable
data class MarketQuote(
    val itemId: String? = null,
    val bid: Double = 0.0,
    val ask: Double = 0.0,
    val yourStock: Long = 0,
    val marketStock: Long = 0,
    val updatedAtMillis: Long = 0L,
)

enum class PriceSource { BID, ASK }

@Singleton
class ItemPriceRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val dataKey = stringPreferencesKey("item_prices_json")
    private val dataKeyIsekai = stringPreferencesKey("item_prices_isekai_json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 主世界与异世界（赛季服）的市场、货币完全不互通，参考价必须各自维护：
     * 异世界一套价格表，赛季结束把物品寄回主世界时也不会污染主世界行情。
     */
    private fun keyFor(isekai: Boolean) = if (isekai) dataKeyIsekai else dataKey

    val snapshot: StateFlow<ItemPriceSnapshot> = combine(
        context.itemPriceDataStore.data,
        preferencesRepository.prefs.map { it.isekaiMode }.distinctUntilChanged(),
    ) { prefs, isekai ->
        decode(prefs[keyFor(isekai)], isekai)
    }.stateIn(scope, SharingStarted.Eagerly, ItemPriceSnapshot(prices = defaultPrices()))

    /** Current reference price of [name] in Credits, or null/0 when unknown. */
    fun priceOf(name: String): Double? = snapshot.value.prices[name]?.takeIf { it > 0.0 }

    /** Sum of price * count for every known item; unknown items contribute 0. */
    fun valueOf(items: Map<String, Long>): Double =
        items.entries.sumOf { (name, count) -> (priceOf(name) ?: 0.0) * count }

    suspend fun setPrice(name: String, price: Double?) = update { cur ->
        val m = cur.prices.toMutableMap()
        if (price == null || price <= 0.0) m[name] = 0.0 else m[name] = price
        cur.copy(prices = m)
    }

    suspend fun setPrices(prices: Map<String, Double>, replace: Boolean = false) = update { cur ->
        cur.copy(prices = if (replace) prices else cur.prices + prices)
    }

    /** Store the latest market quotes (from `?s=Bazaar&ss=mk&screen=browseitems&filter=..`). */
    suspend fun saveMarketQuotes(quotes: Map<String, MarketQuote>) = update { cur ->
        cur.copy(marketQuotes = cur.marketQuotes + quotes)
    }

    /**
     * Copy market quotes into reference prices for [names] (or every quoted item when null),
     * falling back to the other side when the requested side is empty (HV Utils behaviour).
     */
    suspend fun applyMarketQuotes(source: PriceSource, names: Collection<String>? = null) = update { cur ->
        val m = cur.prices.toMutableMap()
        val targets = names ?: cur.marketQuotes.keys
        targets.forEach { name ->
            val q = cur.marketQuotes[name] ?: return@forEach
            val primary = if (source == PriceSource.BID) q.bid else q.ask
            val alt = if (source == PriceSource.BID) q.ask else q.bid
            val p = if (primary > 0) primary else alt
            if (p > 0) m[name] = p
        }
        cur.copy(prices = m)
    }

    suspend fun resetPrices() {
        val isekai = currentWorldIsekai()
        context.itemPriceDataStore.edit { prefs ->
            val key = keyFor(isekai)
            prefs[key] = json.encodeToString(
                ItemPriceSnapshot(
                    prices = defaultPricesFor(isekai),
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun currentWorldIsekai(): Boolean =
        runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)

    private suspend fun update(transform: (ItemPriceSnapshot) -> ItemPriceSnapshot) {
        val isekai = currentWorldIsekai()
        context.itemPriceDataStore.edit { prefs ->
            val key = keyFor(isekai)
            val cur = decode(prefs[key], isekai)
            prefs[key] = json.encodeToString(transform(cur).copy(updatedAtMillis = System.currentTimeMillis()))
        }
    }

    private fun decode(raw: String?, isekai: Boolean): ItemPriceSnapshot {
        if (raw.isNullOrBlank()) return ItemPriceSnapshot(prices = defaultPricesFor(isekai))
        return runCatching { json.decodeFromString<ItemPriceSnapshot>(raw) }
            .getOrElse { ItemPriceSnapshot(prices = defaultPricesFor(isekai)) }
    }

    companion object {
        /** Item groups copied from HV Utils `$price.groups`. */
        val GROUPS: Map<String, List<String>> = linkedMapOf(
            "Consumables" to listOf(
                "Health Draught", "Health Potion", "Health Elixir", "Mana Draught", "Mana Potion", "Mana Elixir",
                "Spirit Draught", "Spirit Potion", "Spirit Elixir", "Last Elixir", "Energy Drink", "Caffeinated Candy",
                "Infusion of Flames", "Infusion of Frost", "Infusion of Lightning", "Infusion of Storms",
                "Infusion of Divinity", "Infusion of Darkness", "Scroll of Swiftness", "Scroll of Protection",
                "Scroll of the Avatar", "Scroll of Absorption", "Scroll of Shadows", "Scroll of Life", "Scroll of the Gods",
                "Flower Vase", "Bubble-Gum",
            ),
            "Materials" to listOf(
                "Low-Grade Cloth", "Mid-Grade Cloth", "High-Grade Cloth", "Low-Grade Leather", "Mid-Grade Leather",
                "High-Grade Leather", "Low-Grade Metals", "Mid-Grade Metals", "High-Grade Metals", "Low-Grade Wood",
                "Mid-Grade Wood", "High-Grade Wood", "Scrap Cloth", "Scrap Leather", "Scrap Metal", "Scrap Wood",
                "Energy Cell", "Crystallized Phazon", "Shade Fragment", "Repurposed Actuator", "Defense Matrix Modulator",
                "Binding of Slaughter", "Binding of Balance", "Binding of Isaac", "Binding of Destruction",
                "Binding of Focus", "Binding of Friendship", "Binding of Protection", "Binding of Warding",
                "Binding of the Fleet", "Binding of the Barrier", "Binding of the Nimble", "Binding of Negation",
                "Binding of the Elementalist", "Binding of the Heaven-sent", "Binding of the Demon-fiend",
                "Binding of the Curse-weaver", "Binding of the Earth-walker", "Binding of Surtr", "Binding of Niflheim",
                "Binding of Mjolnir", "Binding of Freyr", "Binding of Heimdall", "Binding of Fenrir",
                "Binding of Dampening", "Binding of Stoneskin", "Binding of Deflection", "Binding of the Ox",
                "Binding of the Raccoon", "Binding of the Cheetah", "Binding of the Turtle", "Binding of the Fox",
                "Binding of the Owl", "Peerless Weapon Core", "Legendary Weapon Core", "Peerless Staff Core",
                "Legendary Staff Core", "Peerless Armor Core", "Legendary Armor Core", "Voidseeker Shard",
                "Aether Shard", "Featherweight Shard", "Amnesia Shard",
            ),
            "Trophies" to listOf(
                "ManBearPig Tail", "Holy Hand Grenade of Antioch", "Mithra's Flower", "Dalek Voicebox",
                "Lock of Blue Hair", "Bunny-Girl Costume", "Hinamatsuri Doll", "Broken Glasses", "Black T-Shirt",
                "Sapling", "Unicorn Horn", "Noodly Appendage", "Precursor Necklace",
            ),
            "Crystals" to listOf(
                "Crystal of Vigor", "Crystal of Finesse", "Crystal of Swiftness", "Crystal of Fortitude",
                "Crystal of Cunning", "Crystal of Knowledge", "Crystal of Flames", "Crystal of Frost",
                "Crystal of Lightning", "Crystal of Tempest", "Crystal of Devotion", "Crystal of Corruption",
            ),
            "Figures" to listOf(
                "Twilight Sparkle Figurine", "Rainbow Dash Figurine", "Applejack Figurine", "Fluttershy Figurine",
                "Pinkie Pie Figurine", "Rarity Figurine", "Trixie Figurine", "Princess Celestia Figurine",
                "Princess Luna Figurine", "Apple Bloom Figurine", "Scootaloo Figurine", "Sweetie Belle Figurine",
                "Big Macintosh Figurine", "Spitfire Figurine", "Derpy Hooves Figurine", "Lyra Heartstrings Figurine",
                "Octavia Figurine", "Zecora Figurine", "Cheerilee Figurine", "Vinyl Scratch Figurine",
                "Daring Do Figurine", "Doctor Whooves Figurine", "Berry Punch Figurine", "Bon-Bon Figurine",
                "Fluffle Puff Figurine", "Angel Bunny Figurine", "Gummy Figurine",
            ),
        )

        /** Market browse filters (`&filter=`) used by HentaiVerse. */
        val MARKET_FILTERS: Map<String, String> = linkedMapOf(
            "co" to "Consumables", "ma" to "Materials", "tr" to "Trophies",
            "ar" to "Artifacts", "fi" to "Figures", "mo" to "Monster Items",
        )

        private val DEFAULTS = mapOf(
            "Peerless Weapon Core" to 500_000.0,
            "Peerless Staff Core" to 500_000.0,
            "Peerless Armor Core" to 500_000.0,
        )

        fun defaultPrices(): Map<String, Double> {
            val m = linkedMapOf<String, Double>()
            GROUPS.values.forEach { g -> g.forEach { m[it] = 0.0 } }
            m.putAll(DEFAULTS)
            return m
        }

        /**
         * 异世界参考价起点：保留全部条目（便于录入）但一律为 0。
         * 主世界的内置默认价（如 Core 500k）是主世界经济体量下的数值，套到赛季服会严重误导。
         */
        fun emptyPrices(): Map<String, Double> {
            val m = linkedMapOf<String, Double>()
            GROUPS.values.forEach { g -> g.forEach { m[it] = 0.0 } }
            return m
        }

        fun defaultPricesFor(isekai: Boolean): Map<String, Double> =
            if (isekai) emptyPrices() else defaultPrices()
    }
}
