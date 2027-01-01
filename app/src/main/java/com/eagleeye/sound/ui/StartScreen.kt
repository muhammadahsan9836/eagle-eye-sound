@file:OptIn(ExperimentalLayoutApi::class)

package com.eagleeye.sound.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eagleeye.sound.car.CarStyle
import com.eagleeye.sound.data.Store

/** First screen: your car, your name and one button to start. */
@Composable
fun StartScreen(store: Store, onStart: (String) -> Unit) {
    var name by remember { mutableStateOf(store.driverName) }
    var style by remember { mutableStateOf(store.carStyle) }
    EagleTheme(dark = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(DeepBlack)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Your car says your name",
                color = GlossWhite,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            RealCarView(style.kit, Modifier.fillMaxWidth().height(270.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("My car" to CarStyle.STOCK, "Mild kit" to CarStyle.MILD, "Sport kit" to CarStyle.SPORT).forEach { (label, kit) ->
                    FilterChip(
                        selected = style.kit == kit,
                        onClick = { style = style.copy(kit = kit); store.carStyle = style },
                        label = { Text(label) },
                    )
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(30); store.driverName = name },
                label = { Text("Your name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { onStart(name) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Start the car")
            }
        }
    }
}
