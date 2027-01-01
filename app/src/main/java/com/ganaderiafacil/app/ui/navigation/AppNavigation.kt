package com.ganaderiafacil.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ganaderiafacil.app.data.repository.GanaderiaRepository
import com.ganaderiafacil.app.domain.model.RecordKind
import com.ganaderiafacil.app.ui.home.HomeScreen
import com.ganaderiafacil.app.ui.home.HomeViewModel
import com.ganaderiafacil.app.ui.inventory.InventoryScreen
import com.ganaderiafacil.app.ui.inventory.InventoryViewModel
import com.ganaderiafacil.app.ui.purchase.PurchaseScreen
import com.ganaderiafacil.app.ui.purchase.PurchaseViewModel
import com.ganaderiafacil.app.ui.rental.RentalScreen
import com.ganaderiafacil.app.ui.rental.RentalViewModel
import com.ganaderiafacil.app.ui.sale.SaleScreen
import com.ganaderiafacil.app.ui.sale.SaleViewModel

object Routes {
    const val HOME = "home"
    const val PURCHASE = "purchase?editId={editId}"
    const val SALE = "sale?editId={editId}"
    const val RENTAL = "rental?editId={editId}"
    const val INVENTORY = "inventory"

    fun purchase(editId: String? = null): String =
        if (editId == null) "purchase" else "purchase?editId=$editId"

    fun sale(editId: String? = null): String =
        if (editId == null) "sale" else "sale?editId=$editId"

    fun rental(editId: String? = null): String =
        if (editId == null) "rental" else "rental?editId=$editId"
}

@Composable
fun GanaderiaNavHost(repository: GanaderiaRepository) {
    val navController = rememberNavController()
    val homeViewModel = remember { HomeViewModel(repository) }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = homeViewModel,
                onOpenPurchase = { navController.navigate(Routes.purchase()) },
                onOpenSale = { navController.navigate(Routes.sale()) },
                onOpenRental = { navController.navigate(Routes.rental()) },
                onOpenInventory = { navController.navigate(Routes.INVENTORY) },
                onEditLastRecord = { last ->
                    when (last.kind) {
                        RecordKind.PURCHASE -> navController.navigate(Routes.purchase(last.recordId))
                        RecordKind.SALE -> navController.navigate(Routes.sale(last.recordId))
                        RecordKind.RENTAL -> navController.navigate(Routes.rental(last.recordId))
                    }
                }
            )
        }

        composable(
            route = Routes.PURCHASE,
            arguments = listOf(navArgument("editId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val editId = backStackEntry.arguments?.getString("editId")
            val vm = remember(backStackEntry.id) { PurchaseViewModel(repository, editId) }
            PurchaseScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.SALE,
            arguments = listOf(navArgument("editId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val editId = backStackEntry.arguments?.getString("editId")
            val vm = remember(backStackEntry.id) { SaleViewModel(repository, editId) }
            SaleScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.RENTAL,
            arguments = listOf(navArgument("editId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val editId = backStackEntry.arguments?.getString("editId")
            val vm = remember(backStackEntry.id) { RentalViewModel(repository, editId) }
            RentalScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.INVENTORY) { backStackEntry ->
            val vm = remember(backStackEntry.id) { InventoryViewModel(repository) }
            InventoryScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
