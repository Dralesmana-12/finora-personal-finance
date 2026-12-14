package com.finora.app.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.ui.graphics.vector.ImageVector

object FinoraRoutes {
    const val SIGN_IN = "sign_in"
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val ADD_TRANSACTION = "add_transaction"
    const val TRANSACTION_DETAIL = "transaction_detail/{transactionId}"
    const val BUDGETS = "budgets"
    const val REPORTS = "reports"
    const val PROFILE = "profile"

    // Secondary screens accessible from Profile / Dashboard / Menus
    const val ACCOUNTS = "accounts"
    const val TRANSFER = "transfer"
    const val CATEGORIES = "categories"
    const val SAVINGS_GOALS = "savings_goals"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"

    fun transactionDetail(id: String): String = "transaction_detail/$id"
}

data class BottomNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val bottomNavDestinations = listOf(
    BottomNavDestination(FinoraRoutes.HOME, "Home", Icons.Outlined.Home),
    BottomNavDestination(FinoraRoutes.TRANSACTIONS, "Transactions", Icons.Outlined.ReceiptLong),
    BottomNavDestination(FinoraRoutes.BUDGETS, "Budget", Icons.Outlined.AccountBalanceWallet),
    BottomNavDestination(FinoraRoutes.REPORTS, "Reports", Icons.Outlined.Assessment),
    BottomNavDestination(FinoraRoutes.PROFILE, "Profile", Icons.Outlined.Person)
)
