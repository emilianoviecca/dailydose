package com.emilianoviecca.dailydose.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.emilianoviecca.dailydose.ui.components.GradientButton
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.DailyDoseTheme
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss

/** Informativa sull'uso dei dati di Health Connect, richiesta per mostrare la schermata dei permessi. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DailyDoseTheme {
                Column(
                    Modifier.fillMaxSize().background(MidnightAbyss).systemBarsPadding()
                        .verticalScroll(rememberScrollState()).padding(24.dp)
                ) {
                    Text("DailyDose e Health Connect", style = DD.h1, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "DailyDose legge da Health Connect solo i dati che autorizzi: allenamenti (tipo di attività, data, durata), " +
                            "distanza, calorie, frequenza cardiaca media, dislivello, passi e peso.",
                        style = DD.body,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Servono esclusivamente a mostrare i tuoi allenamenti, i grafici dei progressi e l'andamento del peso dentro l'app.",
                        style = DD.body,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "I dati restano sul telefono: DailyDose non ha un server, non invia dati a nessuno, non li condivide con terze parti " +
                            "e non scrive nulla in Health Connect. Puoi revocare l'accesso in qualsiasi momento dalle impostazioni di Health Connect.",
                        style = DD.body,
                    )
                    Spacer(Modifier.height(28.dp))
                    GradientButton("Ho capito", onClick = { finish() })
                }
            }
        }
    }
}
