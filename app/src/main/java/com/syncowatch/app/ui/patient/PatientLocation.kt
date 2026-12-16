package com.syncowatch.app.ui.patient

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.os.CancellationSignal
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.syncowatch.app.ui.SyncoWatchColors
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull


// =====================================================
// PÁGINA DA LOCALIZAÇÃO DO PACIENTE
// =====================================================

@Composable
fun PatientLocation(
    onVoltar: () -> Unit
) {

    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var localizacao by remember { mutableStateOf<Location?>(null) }
    var aAtualizar by remember { mutableStateOf(false) }
    var mostrarDefinicoes by remember { mutableStateOf(false) }
    var mensagemErro by remember { mutableStateOf<String?>(null) }
    var mostrarAdicionarLocal by rememberSaveable { mutableStateOf(false) }

    fun atualizarLocalizacao() {
        if (aAtualizar) return
        val gestor = contexto.getSystemService(LocationManager::class.java)
        mostrarDefinicoes = false
        mensagemErro = null
        if (gestor == null || !LocationManagerCompat.isLocationEnabled(gestor)) {
            mensagemErro = "Ative a localização do telemóvel e tente novamente."
            mostrarDefinicoes = true
            return
        }
        aAtualizar = true
        localizacao = null
        scope.launch {
            try {
                val resultado = obterLocalizacaoAtual(contexto, gestor)
                localizacao = resultado
                if (resultado == null) {
                    mensagemErro = "Não foi possível obter uma localização recente. Tente novamente."
                }
            } catch (_: SecurityException) {
                mensagemErro = "Autorize a localização nas definições do telemóvel."
            } finally {
                aAtualizar = false
            }
        }
    }

    val pedirLocalizacao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissoes ->
        if (permissoes.values.any { it } || temPermissaoLocalizacao(contexto)) {
            atualizarLocalizacao()
        } else {
            mensagemErro = "Autorize a localização da app para obter a sua posição."
        }
    }

    fun abrirLocalizacao(partilhar: Boolean) {
        val posicao = localizacao ?: return
        if (!temPermissaoLocalizacao(contexto) || !localizacaoRecente(posicao)) {
            localizacao = null
            mensagemErro = "Atualize a localização antes de continuar."
            return
        }
        val coordenadas = "${posicao.latitude},${posicao.longitude}"
        val mapa = Uri.parse("https://www.google.com/maps/search/?api=1")
            .buildUpon()
            .appendQueryParameter("query", coordenadas)
            .build()
        val acao = if (partilhar) {
            val envio = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "A minha localização: $mapa")
            }
            Intent.createChooser(envio, "Partilhar localização")
        } else {
            Intent(Intent.ACTION_VIEW, mapa)
        }
        try {
            contexto.startActivity(acao)
        } catch (_: ActivityNotFoundException) {
            mensagemErro = "Não há uma aplicação disponível para esta ação."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(Modifier.height(20.dp))

        // VOLTAR

        TextButton(
            onClick = onVoltar
        ) {
            Text(
                text = "‹ Voltar",
                color = SyncoWatchColors.AzulPetroleo
            )
        }

        Spacer(Modifier.height(15.dp))

        // CABEÇALHO

        Text(
            text = "A minha localização",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Consulte a posição do telemóvel e escolha com quem a quer partilhar.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(25.dp))

        // =================================================
        // MAPA
        // =================================================

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = SyncoWatchColors.Branco
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 2.dp
            )
        ) {

            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    text = "Localização atual",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SyncoWatchColors.AzulPetroleo
                )

                Spacer(Modifier.height(16.dp))

                val posicao = localizacao
                if (posicao != null) {
                    Text(
                        text = String.format(Locale.getDefault(), "%.5f / %.5f", posicao.latitude, posicao.longitude),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SyncoWatchColors.TextoPrincipal
                    )
                    val hora = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(posicao.time))
                    Text("Obtida às $hora", fontSize = 13.sp, color = SyncoWatchColors.TextoSecundario)
                    if (posicao.hasAccuracy()) {
                        Text(
                            text = "Precisão estimada: ${posicao.accuracy.toInt()} m",
                            fontSize = 13.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }
                } else if (aAtualizar) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("A obter a localização…", fontSize = 13.sp)
                    }
                } else {
                    Text(
                        text = "Toque em Atualizar localização para obter a sua posição.",
                        fontSize = 13.sp,
                        color = SyncoWatchColors.TextoSecundario
                    )
                }

                mensagemErro?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
                if (mostrarDefinicoes) {
                    TextButton(onClick = {
                        try {
                            contexto.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } catch (_: ActivityNotFoundException) {
                            mensagemErro = "Ative a localização nas definições do telemóvel."
                        }
                    }) { Text("Abrir definições de localização") }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (temPermissaoLocalizacao(contexto)) {
                            atualizarLocalizacao()
                        } else {
                            pedirLocalizacao.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            )
                        }
                    },
                    enabled = !aAtualizar,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SyncoWatchColors.AzulPetroleo)
                ) {
                    Text("Atualizar localização")
                }
                if (posicao != null) {
                    OutlinedButton(onClick = { abrirLocalizacao(false) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Abrir no mapa")
                    }
                    OutlinedButton(onClick = { abrirLocalizacao(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Partilhar localização")
                    }
                    Text(
                        text = "É partilhado um link com a posição apresentada.",
                        fontSize = 12.sp,
                        color = SyncoWatchColors.TextoSecundario
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // =================================================
        // PARTILHA DE LOCALIZAÇÃO
        // =================================================

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = SyncoWatchColors.Branco
            )
        ) {

            Column(Modifier.padding(18.dp)) {
                Text(
                    text = "Partilha na app do cuidador",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SyncoWatchColors.AzulPetroleo
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Disponível após a integração com a conta do cuidador.",
                    fontSize = 13.sp,
                    color = SyncoWatchColors.TextoSecundario
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        // =================================================
        // LOCAIS FREQUENTES
        // =================================================

        Text(
            text = "Locais frequentes",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Guarde locais importantes, como casa, escola ou trabalho.",
            fontSize = 13.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = SyncoWatchColors.Branco
            )
        ) {

            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    text = "Ainda não existem locais guardados.",
                    fontSize = 14.sp,
                    color = SyncoWatchColors.TextoSecundario
                )

                Spacer(Modifier.height(18.dp))

                OutlinedButton(
                    onClick = {
                        mostrarAdicionarLocal = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {

                    Text(
                        text = "+ Adicionar local",
                        color = SyncoWatchColors.AzulPetroleo
                    )
                }
            }
        }

        Spacer(Modifier.height(35.dp))
    }

    // =================================================
    // JANELA DE ADICIONAR LOCAL
    // =================================================

    if (mostrarAdicionarLocal) {

        AlertDialog(
            onDismissRequest = {
                mostrarAdicionarLocal = false
            },

            title = {
                Text("Adicionar local")
            },

            text = {
                Text(
                    "Esta funcionalidade estará disponível quando integrarmos o mapa e a base de dados."
                )
            },

            confirmButton = {
                TextButton(
                    onClick = {
                        mostrarAdicionarLocal = false
                    }
                ) {
                    Text("Entendi")
                }
            }
        )
    }
}
private fun temPermissaoLocalizacao(contexto: Context): Boolean =
    temPermissaoPrecisa(contexto) || ContextCompat.checkSelfPermission(
        contexto, Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

private fun temPermissaoPrecisa(contexto: Context): Boolean = ContextCompat.checkSelfPermission(
    contexto, Manifest.permission.ACCESS_FINE_LOCATION
) == PackageManager.PERMISSION_GRANTED

private fun localizacaoRecente(localizacao: Location): Boolean =
    (SystemClock.elapsedRealtimeNanos() - localizacao.elapsedRealtimeNanos) in
            0L..TimeUnit.MINUTES.toNanos(2)

@SuppressLint("MissingPermission")
private suspend fun obterLocalizacaoAtual(contexto: Context, gestor: LocationManager): Location? {
    if (!temPermissaoLocalizacao(contexto)) throw SecurityException("Permissão de localização em falta")
    val fornecedores = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        if (temPermissaoPrecisa(contexto)) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }
    val disponiveis = gestor.getProviders(true)
    for (fornecedor in fornecedores.filter { it in disponiveis }) {
        val localizacao = withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine<Location?> { continuacao ->
                val cancelamento = CancellationSignal()
                continuacao.invokeOnCancellation { cancelamento.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    gestor, fornecedor, cancelamento, ContextCompat.getMainExecutor(contexto)
                ) { continuacao.resume(it) }
            }
        }
        if (localizacao != null && localizacaoRecente(localizacao)) return localizacao
    }
    return null
}
