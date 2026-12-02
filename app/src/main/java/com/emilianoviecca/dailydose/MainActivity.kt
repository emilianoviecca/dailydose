package com.emilianoviecca.dailydose

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.emilianoviecca.dailydose.alarm.Alarms
import com.emilianoviecca.dailydose.health.HealthSync
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.emilianoviecca.dailydose.ui.screens.FitnessScreen
import com.emilianoviecca.dailydose.ui.screens.HomeScreen
import com.emilianoviecca.dailydose.ui.screens.PlanEditScreen
import com.emilianoviecca.dailydose.ui.screens.PlansScreen
import com.emilianoviecca.dailydose.ui.screens.ProfileScreen
import com.emilianoviecca.dailydose.ui.screens.SplashScreen
import com.emilianoviecca.dailydose.ui.screens.SportDetailScreen
import com.emilianoviecca.dailydose.ui.screens.WorkoutEditScreen
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.DailyDoseTheme
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.SlateNavy
import com.emilianoviecca.dailydose.ui.theme.SteelBlue

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("plans", "Farmaci", Icons.Filled.Medication),
    Tab("fitness", "Fitness", Icons.Filled.FitnessCenter),
    Tab("profile", "Profilo", Icons.Filled.Person),
)

class MainActivity : ComponentActivity() {

    private var splashShown = false

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        splashShown = savedInstanceState?.getBoolean("splashShown") ?: false
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(MidnightAbyss.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(SlateNavy.toArgb()),
        )
        Alarms.ensureChannel(this)
        Alarms.rescheduleAsync(this)
        HealthSync.init(this)

        setContent {
            DailyDoseTheme {
                val nav = rememberNavController()
                val start = androidx.compose.runtime.remember { if (splashShown) "home" else "splash" }
                val entry by nav.currentBackStackEntryAsState()
                val route = entry?.destination?.route
                val showBar = TABS.any { it.route == route }
                Scaffold(
                    containerColor = MidnightAbyss,
                    bottomBar = { if (showBar) BottomBar(nav, route) },
                ) { padding ->
                    Box(Modifier.fillMaxSize().background(MidnightAbyss).padding(bottom = padding.calculateBottomPadding())) {
                        NavHost(nav, startDestination = start) {
                            composable("splash") {
                                SplashScreen(onDone = {
                                    splashShown = true
                                    askNotificationPermission()
                                    nav.navigate("home") { popUpTo("splash") { inclusive = true } }
                                })
                            }
                            composable("home") {
                                HomeScreen(
                                    onOpenProfile = { nav.navigateTab("profile") },
                                    onNewPlan = { nav.navigate("plan/0") },
                                    onOpenPlans = { nav.navigateTab("plans") },
                                )
                            }
                            composable("plans") {
                                PlansScreen(onOpen = { nav.navigate("plan/$it") }, onNew = { nav.navigate("plan/0") })
                            }
                            composable("fitness") {
                                FitnessScreen(onOpenSport = { nav.navigate("sport/$it") }, onNew = { nav.navigate("workout/0") })
                            }
                            composable("profile") { ProfileScreen() }
                            composable("plan/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                                val id = e.arguments?.getLong("id")?.takeIf { it > 0 }
                                PlanEditScreen(planId = id, onBack = { nav.popBackStack() })
                            }
                            composable("sport/{key}") { e ->
                                val key = e.arguments?.getString("key") ?: "ALTRO"
                                SportDetailScreen(
                                    sportKey = key,
                                    onBack = { nav.popBackStack() },
                                    onOpenWorkout = { nav.navigate("workout/$it") },
                                    onNew = { nav.navigate("workout/0?sport=$key") },
                                )
                            }
                            composable(
                                "workout/{id}?sport={sport}",
                                arguments = listOf(
                                    navArgument("id") { type = NavType.LongType },
                                    navArgument("sport") { type = NavType.StringType; nullable = true; defaultValue = null },
                                ),
                            ) { e ->
                                val id = e.arguments?.getLong("id")?.takeIf { it > 0 }
                                WorkoutEditScreen(workoutId = id, initialSport = e.arguments?.getString("sport"), onBack = { nav.popBackStack() })
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Modalità "automatico": scarica i nuovi dati da Health Connect a ogni apertura (max ogni 15 minuti)
        val app = applicationContext
        lifecycleScope.launch { runCatching { HealthSync.autoSyncIfDue(app) } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("splashShown", splashShown)
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@androidx.compose.runtime.Composable
private fun BottomBar(nav: NavHostController, current: String?) {
    NavigationBar(containerColor = SlateNavy, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
        TABS.forEach { t ->
            NavigationBarItem(
                selected = current == t.route,
                onClick = { if (current != t.route) nav.navigateTab(t.route) },
                icon = { Icon(t.icon, contentDescription = null) },
                label = { Text(t.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ElectricCyan,
                    selectedTextColor = ElectricCyan,
                    indicatorColor = SteelBlue,
                    unselectedIconColor = CoolMist,
                    unselectedTextColor = CoolMist,
                ),
            )
        }
    }
}
