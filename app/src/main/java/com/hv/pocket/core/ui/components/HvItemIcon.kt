package com.hv.pocket.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.hv.pocket.R

/** 用户提供的消耗品矢量图标；未覆盖物品继续使用文字占位。 */
@Composable
fun HvItemIcon(name: String, modifier: Modifier = Modifier) {
    val resource = when (name.trim().lowercase()) {
        "health draught" -> R.drawable.ic_item_health_draught
        "mana draught" -> R.drawable.ic_item_mana_draught
        "spirit draught" -> R.drawable.ic_item_spirit_draught
        "health potion" -> R.drawable.ic_item_health_potion
        "mana potion" -> R.drawable.ic_item_mana_potion
        "spirit potion" -> R.drawable.ic_item_spirit_potion
        "health elixir" -> R.drawable.ic_item_health_elixir
        "mana elixir" -> R.drawable.ic_item_mana_elixir
        "spirit elixir" -> R.drawable.ic_item_spirit_elixir
        "last elixir" -> R.drawable.ic_item_last_elixir
        "scroll of swiftness" -> R.drawable.ic_item_scroll_swiftness
        "scroll of protection" -> R.drawable.ic_item_scroll_protection
        "scroll of the avatar" -> R.drawable.ic_item_scroll_avatar
        "scroll of absorption" -> R.drawable.ic_item_scroll_absorption
        "scroll of shadows" -> R.drawable.ic_item_scroll_shadows
        "scroll of life" -> R.drawable.ic_item_scroll_life
        "scroll of the gods" -> R.drawable.ic_item_scroll_gods
        "energy drink" -> R.drawable.ic_item_energy_drink
        "caffeinated candy" -> R.drawable.ic_item_caffeinated_candy
        "infusion of flames" -> R.drawable.ic_item_infusion_flames
        "infusion of frost" -> R.drawable.ic_item_infusion_frost
        "infusion of lightning" -> R.drawable.ic_item_infusion_lightning
        "infusion of storms" -> R.drawable.ic_item_infusion_storms
        "infusion of divinity" -> R.drawable.ic_item_infusion_divinity
        "infusion of darkness" -> R.drawable.ic_item_infusion_darkness
        "infusion of gaia" -> R.drawable.ic_item_infusion_gaia
        "bubble-gum", "bubble gum" -> R.drawable.ic_item_bubble_gum
        "flower vase" -> R.drawable.ic_item_flower_vase
        else -> null
    }
    if (resource != null) {
        Image(painterResource(resource), contentDescription = name, modifier = modifier)
    } else {
        val vectorSpec = androidx.compose.runtime.remember(name) { resolveItemArtSpec(name) }
        if (vectorSpec != null) {
            HvItemVectorCanvas(spec = vectorSpec, modifier = modifier)
        } else {
            androidx.compose.foundation.layout.Box(modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Inventory2,
                    contentDescription = null,
                    modifier = Modifier,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun trophyTierBadgeColor(tier: Int): androidx.compose.ui.graphics.Color = when (tier) {
    2 -> androidx.compose.ui.graphics.Color(0xFF607D8B)
    3 -> androidx.compose.ui.graphics.Color(0xFF43A047)
    4 -> androidx.compose.ui.graphics.Color(0xFF1E88E5)
    5 -> androidx.compose.ui.graphics.Color(0xFF8E24AA)
    6 -> androidx.compose.ui.graphics.Color(0xFFFB8C00)
    7, 8 -> androidx.compose.ui.graphics.Color(0xFFF4511E)
    else -> androidx.compose.ui.graphics.Color(0xFFD81B60)
}

/** 选择器共用模板：保留原始名称用于图标匹配，显示名称可携带槽位、数量等信息；奖杯自动附带 T2~T10 等级徽章。 */
@Composable
fun HvItemLabel(
    name: String,
    label: String,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val trophyTier = androidx.compose.runtime.remember(name) {
        com.hv.pocket.core.hv.HvDictionary.trophyTier(name)
    }
    androidx.compose.foundation.layout.Row(
        modifier = modifier,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
    ) {
        HvItemIcon(name, Modifier.size(iconSize))
        Text(label, style = style, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (trophyTier != null && !label.contains("[T$trophyTier]", ignoreCase = true)) {
            val badgeColor = trophyTierBadgeColor(trophyTier)
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                color = badgeColor.copy(alpha = 0.16f),
            ) {
                Text(
                    text = "T$trophyTier",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}
