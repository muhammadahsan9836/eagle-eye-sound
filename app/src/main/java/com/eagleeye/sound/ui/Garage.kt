@file:OptIn(ExperimentalLayoutApi::class)

package com.eagleeye.sound.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.ble.BleManager
import com.eagleeye.sound.ble.HubState
import com.eagleeye.sound.car.CarStyle

private val PAINTS = listOf(
    "Pearl white" to 0xF4F6F9, "Black" to 0x24262B, "Silver" to 0xAEB4BD,
    "Red" to 0xC8102E, "Blue" to 0x1F4FBF, "Yellow" to 0xF2C200,
)

private val RIMS = listOf("Silver" to 0xB9C0CA, "Black" to 0x2A2D33, "Gold" to 0xC9A13B, "White" to 0xF4F6F9)

private val ANGLES = listOf(
    Triple("Front", 0f, 6f), Triple("Side", 90f, 5f), Triple("Rear", 180f, 8f),
    Triple("Top", 90f, 80f), Triple("Hero", 35f, 14f),
)

/** Full screen car: free rotation, paint, camera angles and headlights. */
@Composable
fun GarageScreen(
    state: HubState,
    ble: BleManager,
    style: CarStyle,
    onStyle: (CarStyle) -> Unit,
    autoSpin: Boolean,
    onAutoSpin: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val camera = remember { CarCamera() }
    var threeD by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Garage", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onClose) { Text("Close") }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!threeD, { threeD = false }, { Text("Real photos") })
            FilterChip(threeD, { threeD = true }, { Text("3D model") })
        }
        if (!threeD) {
            RealCarView(style.plate, style.kit, Modifier.fillMaxWidth().weight(1f))
        } else {
            CarView(
                style = style,
                glow = if (state.setup.lightsOn) state.setup.color else null,
                playing = state.playing,
                autoSpin = autoSpin,
                freeLook = true,
                camera = camera,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ANGLES.forEach { (name, yaw, pitch) ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onAutoSpin(false)
                            camera.yaw = yaw
                            camera.pitch = pitch
                            camera.zoom = 1f
                        },
                        label = { Text(name) },
                    )
                }
                FilterChip(selected = autoSpin, onClick = { onAutoSpin(!autoSpin) }, label = { Text("Auto spin") })
                FilterChip(
                    selected = state.setup.lightsOn,
                    onClick = { ble.setLights(!state.setup.lightsOn) },
                    label = { Text("Headlights") },
                )
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("My car" to CarStyle.STOCK, "Mild kit" to CarStyle.MILD, "Sport kit" to CarStyle.SPORT).forEach { (name, kit) ->
                FilterChip(style.kit == kit, { onStyle(style.copy(kit = kit)) }, { Text(name) })
            }
        }
        OutlinedTextField(
            value = style.plate,
            onValueChange = { onStyle(style.copy(plate = it.uppercase().take(8))) },
            label = { Text("Number plate (stays on this phone)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (threeD) {
            FilterChip(style.blackRoof, { onStyle(style.copy(blackRoof = !style.blackRoof)) }, { Text("Black roof") })
            Swatches("Paint", PAINTS, style.paint) { onStyle(style.copy(paint = it)) }
            Swatches("Rims", RIMS, style.rim) { onStyle(style.copy(rim = it)) }
        }
    }
}

@Composable
private fun Swatches(title: String, colors: List<Pair<String, Int>>, selected: Int, onPick: (Int) -> Unit) {
    Row(
        Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title)
        colors.forEach { (name, value) ->
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(rgb(value))
                    .border(if (selected == value) 4.dp else 1.dp, if (selected == value) EagleRed else Steel, CircleShape)
                    .semantics { contentDescription = "$title $name" }
                    .clickable { onPick(value) },
            )
        }
    }
}
