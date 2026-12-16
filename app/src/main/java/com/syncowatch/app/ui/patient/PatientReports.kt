package com.syncowatch.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syncowatch.app.ui.SyncoWatchColors

data class PatientReport(
    val id: Long,
    val titulo: String,
    val descricao: String?,
    val data: String
)

@Composable
fun PatientReports(
    onVoltar: () -> Unit,
    relatorios: List<PatientReport> = emptyList(),
    aCarregar: Boolean = false,
    mensagemErro: String? = null,
    onTentarNovamente: (() -> Unit)? = null,
    onVerPdf: ((Long) -> Unit)? = null,
    onDescarregarPdf: ((Long) -> Unit)? = null
) {
    var pesquisa by rememberSaveable { mutableStateOf("") }
    val termo = pesquisa.trim()
    val resultados = relatorios.filter { relatorio ->
        relatorio.titulo.contains(termo, ignoreCase = true) ||
                relatorio.descricao.orEmpty().contains(termo, ignoreCase = true) ||
                relatorio.data.contains(termo, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = onVoltar) {
                Text("‹ Voltar", color = SyncoWatchColors.AzulPetroleo)
            }
            Text(
                text = "Relatórios",
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Consulte os relatórios disponibilizados pelo seu médico.",
                color = SyncoWatchColors.TextoSecundario
            )
        }

        if (relatorios.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = pesquisa,
                    onValueChange = { pesquisa = it },
                    label = { Text("Pesquisar relatórios") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        when {
            aCarregar -> item {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                Text("A carregar relatórios…")
            }

            !mensagemErro.isNullOrBlank() -> item {
                Text(mensagemErro, color = MaterialTheme.colorScheme.error)
                if (onTentarNovamente != null) {
                    TextButton(onClick = onTentarNovamente) {
                        Text("Tentar novamente")
                    }
                }
            }

            relatorios.isEmpty() -> item {
                Text(
                    "Ainda não há relatórios disponíveis.",
                    color = SyncoWatchColors.TextoSecundario
                )
            }

            resultados.isEmpty() -> item {
                Text(
                    "Nenhum relatório corresponde à pesquisa.",
                    color = SyncoWatchColors.TextoSecundario
                )
            }
        }

        items(resultados, key = { it.id }) { relatorio ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = SyncoWatchColors.Branco
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = relatorio.titulo,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = SyncoWatchColors.AzulPetroleo
                    )
                    Text(relatorio.data, color = SyncoWatchColors.TextoSecundario)

                    relatorio.descricao?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = SyncoWatchColors.TextoPrincipal)
                    }

                    Button(
                        onClick = { onVerPdf?.invoke(relatorio.id) },
                        enabled = onVerPdf != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ver PDF")
                    }

                    OutlinedButton(
                        onClick = { onDescarregarPdf?.invoke(relatorio.id) },
                        enabled = onDescarregarPdf != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Descarregar PDF")
                    }
                }
            }
        }
    }
}