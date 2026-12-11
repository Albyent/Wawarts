package app.wawarts.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import app.wawarts.domain.AccountType

object WawartsIcons {
    fun byKey(key: String?): ImageVector = when (key?.lowercase()) {
        "food" -> Icons.Rounded.Restaurant
        "transit" -> Icons.Rounded.DirectionsTransit
        "grocery" -> Icons.Rounded.ShoppingCart
        "bolt" -> Icons.Rounded.Bolt
        "school" -> Icons.Rounded.School
        "bag" -> Icons.Rounded.ShoppingBag
        "coffee" -> Icons.Rounded.LocalCafe
        "repeat" -> Icons.Rounded.Repeat
        "health" -> Icons.Rounded.Favorite
        "loan" -> Icons.Rounded.Handshake
        "spark" -> Icons.Rounded.AutoAwesome
        "wallet" -> Icons.Rounded.AccountBalanceWallet
        "ewallet" -> Icons.Rounded.Smartphone
        "bank" -> Icons.Rounded.AccountBalance
        "cash" -> Icons.Rounded.Payments
        "savings" -> Icons.Rounded.Savings
        "card" -> Icons.Rounded.CreditCard
        "swap" -> Icons.Rounded.SwapHoriz
        "work" -> Icons.Rounded.Work
        else -> Icons.Rounded.Sell
    }

    fun forAccountType(type: AccountType): ImageVector = when (type) {
        AccountType.CASH -> Icons.Rounded.Payments
        AccountType.EWALLET -> Icons.Rounded.Smartphone
        AccountType.BANK -> Icons.Rounded.AccountBalance
        AccountType.SAVINGS -> Icons.Rounded.Savings
        AccountType.CREDIT_CARD -> Icons.Rounded.CreditCard
    }

    val categoryIconKeys = listOf(
        "food", "transit", "grocery", "bolt", "school",
        "bag", "coffee", "repeat", "health", "loan", "work", "spark"
    )

    val swatchColors = listOf(
        0xFF2DD4A8L,
        0xFF38BDF8L,
        0xFF818CF8L,
        0xFFF97316L,
        0xFFF59E0BL,
        0xFF22C55EL,
        0xFFEC4899L,
        0xFFA855F7L,
        0xFFEF4444L,
        0xFF14B8A6L,
        0xFF64748BL
    )
}
