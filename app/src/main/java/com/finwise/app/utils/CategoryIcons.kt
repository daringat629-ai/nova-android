package com.finwise.app.utils

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryIcons {
    val all: Map<String, ImageVector> = linkedMapOf(
        "food" to Icons.Filled.ShoppingBasket, "transport" to Icons.Filled.DirectionsCar, "home" to Icons.Filled.Home,
        "bills" to Icons.Filled.Receipt, "phone" to Icons.Filled.Wifi, "health" to Icons.Filled.LocalHospital,
        "education" to Icons.Filled.School, "cafe" to Icons.Filled.LocalCafe, "fun" to Icons.Filled.SportsEsports,
        "shopping" to Icons.Filled.ShoppingCart, "clothes" to Icons.Filled.Checkroom, "gift" to Icons.Filled.CardGiftcard,
        "savings" to Icons.Filled.Savings, "salary" to Icons.Filled.Payments, "work" to Icons.Filled.Work,
        "pets" to Icons.Filled.Pets, "travel" to Icons.Filled.Flight, "sport" to Icons.Filled.FitnessCenter,
        "other" to Icons.Filled.Category,
    )
    fun get(key: String): ImageVector = all[key] ?: Icons.Filled.Category
}
