package com.cs407.firstandroidxrapp

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cs407.firstandroidxrapp.ui.theme.FirstAndroidXRAppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FirstAndroidXRAppTheme {
                CookieClickerGame(viewModel = viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveData(applicationContext)
    }
}

class GameViewModel : ViewModel() {
    var cookieCount by mutableStateOf(0L)
    var clickPower by mutableStateOf(1)
    var autoClickerLevel by mutableStateOf(0)
    var grandmaLevel by mutableStateOf(0)
    var factoryLevel by mutableStateOf(0)
    var mineLevel by mutableStateOf(0)
    var offlineGains by mutableStateOf<Long?>(null)
        private set
    private var autoClickerJob: Job? = null

    fun loadData(context: Context) {
        val sharedPreferences = context.getSharedPreferences("CookieClicker", Context.MODE_PRIVATE)
        cookieCount = sharedPreferences.getLong("cookieCount", 0L)
        clickPower = sharedPreferences.getInt("clickPower", 1)
        autoClickerLevel = sharedPreferences.getInt("autoClickerLevel", 0)
        grandmaLevel = sharedPreferences.getInt("grandmaLevel", 0)
        factoryLevel = sharedPreferences.getInt("factoryLevel", 0)
        mineLevel = sharedPreferences.getInt("mineLevel", 0)

        val lastClosedTime = sharedPreferences.getLong("lastClosedTime", 0L)
        val currentTime = System.currentTimeMillis()
        val cookiesPerSecond = autoClickerLevel + (grandmaLevel * 5) + (factoryLevel * 25) + (mineLevel * 100)

        if (lastClosedTime > 0 && cookiesPerSecond > 0) {
            val timeDifferenceSeconds = (currentTime - lastClosedTime) / 1000
            val offlineEarnings = timeDifferenceSeconds * cookiesPerSecond
            if (offlineEarnings > 0) {
                cookieCount += offlineEarnings
                offlineGains = offlineEarnings
            }
        }

        startAutoClicker()
    }

    fun clearOfflineGains() {
        offlineGains = null
    }

    fun saveData(context: Context) {
        val sharedPreferences = context.getSharedPreferences("CookieClicker", Context.MODE_PRIVATE)
        with(sharedPreferences.edit()) {
            putLong("cookieCount", cookieCount)
            putInt("clickPower", clickPower)
            putInt("autoClickerLevel", autoClickerLevel)
            putInt("grandmaLevel", grandmaLevel)
            putInt("factoryLevel", factoryLevel)
            putInt("mineLevel", mineLevel)
            putLong("lastClosedTime", System.currentTimeMillis())
            apply()
        }
    }

    fun onCookieClicked() {
        cookieCount += clickPower
    }

    private fun upgrade(cost: Int, action: () -> Unit, context: Context) {
        if (cookieCount >= cost) {
            cookieCount -= cost
            action()
            startAutoClicker()
        }
    }

    fun upgradeClickPower(context: Context) = upgrade(clickPower * 10, { clickPower++ }, context)
    fun upgradeAutoClicker(context: Context) = upgrade(autoClickerLevel * 50 + 50, { autoClickerLevel++ }, context)
    fun upgradeGrandma(context: Context) = upgrade(grandmaLevel * 200 + 100, { grandmaLevel++ }, context)
    fun upgradeFactory(context: Context) = upgrade(factoryLevel * 1000 + 500, { factoryLevel++ }, context)
    fun upgradeMine(context: Context) = upgrade(mineLevel * 5000 + 2000, { mineLevel++ }, context)

    private fun startAutoClicker() {
        autoClickerJob?.cancel()
        val cookiesPerSecond = autoClickerLevel + (grandmaLevel * 5) + (factoryLevel * 25) + (mineLevel * 100)
        if (cookiesPerSecond > 0) {
            autoClickerJob = viewModelScope.launch {
                while (true) {
                    delay(1000)
                    cookieCount += cookiesPerSecond
                }
            }
        }
    }
}

@Composable
fun CookieClickerGame(viewModel: GameViewModel) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.loadData(context)
    }

    val offlineGains = viewModel.offlineGains
    if (offlineGains != null && offlineGains > 0) {
        AlertDialog(
            onDismissRequest = { viewModel.clearOfflineGains() },
            title = { Text("Welcome Back!") },
            text = { Text("You earned $offlineGains cookies while you were away.") },
            confirmButton = {
                Button(onClick = { viewModel.clearOfflineGains() }) {
                    Text("Awesome!")
                }
            }
        )
    }

    AnimatedGradientBackground {
        Row(Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Cookies: ${viewModel.cookieCount}",
                        fontSize = 40.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(32.dp))

                    var clickPosition by remember { mutableStateOf<Offset?>(null) }
                    val scale by animateFloatAsState(if (clickPosition != null) 1.2f else 1f, label = "cookieScale")

                    LaunchedEffect(clickPosition) {
                        if (clickPosition != null) {
                            delay(100)
                            clickPosition = null
                        }
                    }

                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_cookie),
                            contentDescription = "Cookie",
                            modifier = Modifier
                                .size(200.dp)
                                .scale(scale)
                                .pointerInput(Unit) {
                                    detectTapGestures(onTap = { offset ->
                                        clickPosition = offset
                                        viewModel.onCookieClicked()
                                    })
                                }
                        )
                        if (clickPosition != null) {
                            Canvas(modifier = Modifier.size(200.dp)) { 
                                drawCircle(Color.White.copy(alpha = 0.5f), radius = 50f, center = clickPosition!!)
                            }
                        }
                    }
                }
            }
            UpgradesPanel(viewModel, Modifier.weight(0.5f))
        }
    }
}


@Composable
fun AnimatedGradientBackground(content: @Composable BoxScope.() -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "backgroundAnimation")
    val color1 by infiniteTransition.animateColor(
        initialValue = Color(0xFF0D47A1),
        targetValue = Color(0xFF42A5F5),
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "color1"
    )
    val color2 by infiniteTransition.animateColor(
        initialValue = Color(0xFF1976D2),
        targetValue = Color(0xFF0D47A1),
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "color2"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(color1, color2)
                )
            ),
        content = content
    )
}

data class Upgrade(val icon: Int, val title: String, val level: Int, val cost: Int, val onClick: () -> Unit)

@Composable
fun UpgradesPanel(viewModel: GameViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val upgrades = listOf(
        Upgrade(R.drawable.ic_clicking_power, "Clicking Power", viewModel.clickPower, viewModel.clickPower * 10) { viewModel.upgradeClickPower(context) },
        Upgrade(R.drawable.ic_auto_clicker, "Auto Clicker", viewModel.autoClickerLevel, viewModel.autoClickerLevel * 50 + 50) { viewModel.upgradeAutoClicker(context) },
        Upgrade(R.drawable.ic_grandma, "Grandma", viewModel.grandmaLevel, viewModel.grandmaLevel * 200 + 100) { viewModel.upgradeGrandma(context) },
        Upgrade(R.drawable.ic_factory, "Factory", viewModel.factoryLevel, viewModel.factoryLevel * 1000 + 500) { viewModel.upgradeFactory(context) },
        Upgrade(R.drawable.ic_mine, "Mine", viewModel.mineLevel, viewModel.mineLevel * 5000 + 2000) { viewModel.upgradeMine(context) }
    )

    LazyColumn(modifier = modifier.padding(16.dp)) {
        item {
            Text(text = "Upgrades", fontSize = 24.sp, color = Color.White)
            Spacer(modifier = Modifier.height(16.dp))
        }
        items(upgrades) { upgrade ->
            UpgradeButton(upgrade, viewModel.cookieCount)
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun UpgradeButton(upgrade: Upgrade, cookieCount: Long) {
    val canAfford = cookieCount >= upgrade.cost
    Button(
        onClick = upgrade.onClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = canAfford,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (canAfford) Color(0xFF4CAF50) else Color(0xFFF44336),
            disabledContainerColor = Color.Gray.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painter = painterResource(id = upgrade.icon), contentDescription = upgrade.title)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = upgrade.title)
                Text(text = "Level: ${upgrade.level}")
            }
            Text(text = "Cost: ${upgrade.cost}")
        }
    }
}
