package com.syncowatch.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syncowatch.app.ui.SyncoWatchColors
import com.syncowatch.app.ui.theme.SyncoWatchTheme

// Mensagens recebidas da API. Não são criadas conversas fictícias na aplicação.
data class PatientChatMessage(
    val id: Int,
    val texto: String,
    val enviadaPeloPaciente: Boolean
)

@Composable
fun PatientMessages(
    onVoltar: () -> Unit,
    mensagens: List<PatientChatMessage> = emptyList(),
    onEnviarMensagem: ((String) -> Unit)? = null,
    aEnviar: Boolean = false
) {
    var textoMensagem by remember { mutableStateOf("") }

    fun enviarMensagem() {
        val texto = textoMensagem.trim()
        if (texto.isNotEmpty() && onEnviarMensagem != null && !aEnviar) {
            // Envia o pedido ao responsável pela API.
            // Não adiciona localmente uma mensagem como se tivesse sido entregue.
            onEnviarMensagem(texto)
            // O texto permanece até à confirmação do servidor; a camada superior
            // deverá atualizar a lista e o estado de envio quando a API responder.
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
    ) {

        // CABEÇALHO

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SyncoWatchColors.Branco)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TextButton(
                onClick = onVoltar
            ) {
                Text(
                    text = "‹ Voltar",
                    color = SyncoWatchColors.AzulPetroleo
                )
            }

            Spacer(Modifier.width(12.dp))

            Column {

                Text(
                    text = "Mensagens",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = SyncoWatchColors.AzulPetroleo
                )

                Text(
                    text = "Conversa com o médico",
                    fontSize = 12.sp,
                    color = SyncoWatchColors.TextoSecundario
                )
            }
        }

        // A ausência de mensagens não implica que tenham sido recebidas mensagens.

        // LISTA DE MENSAGENS

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            if (mensagens.isEmpty()) {
                item {
                    Text(
                        text = "Ainda não existem mensagens disponíveis.",
                        fontSize = 14.sp,
                        color = SyncoWatchColors.TextoSecundario,
                        modifier = Modifier.padding(vertical = 22.dp)
                    )
                }
            }
            items(
                items = mensagens,
                key = { it.id }
            ) { mensagem ->
                MessageBubble(mensagem)
            }
        }

        // CAMPO DE ENVIO

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SyncoWatchColors.Branco)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            OutlinedTextField(
                enabled = onEnviarMensagem != null && !aEnviar,
                value = textoMensagem,
                onValueChange = {
                    textoMensagem = it
                },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(if (onEnviarMensagem == null) "Envio disponível após ligação ao servidor" else "Escreva uma mensagem...")
                },
                shape = RoundedCornerShape(20.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(
                    onSend = {
                        enviarMensagem()
                    }
                )
            )

            Button(
                onClick = {
                    enviarMensagem()
                },
                enabled = textoMensagem.isNotBlank() && onEnviarMensagem != null && !aEnviar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyncoWatchColors.AzulPetroleo
                )
            ) {
                Text("Enviar")
            }
        }
    }
}


// BALÃO DE MENSAGEM

@Composable
private fun MessageBubble(
    mensagem: PatientChatMessage
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mensagem.enviadaPeloPaciente) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {

        Surface(
            modifier = Modifier.widthIn(max = 290.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (mensagem.enviadaPeloPaciente) 18.dp else 4.dp,
                bottomEnd = if (mensagem.enviadaPeloPaciente) 4.dp else 18.dp
            ),
            color = if (mensagem.enviadaPeloPaciente) {
                SyncoWatchColors.AzulPetroleo
            } else {
                SyncoWatchColors.Branco
            },
            shadowElevation = 2.dp
        ) {

            Text(
                text = mensagem.texto,
                modifier = Modifier.padding(14.dp),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = if (mensagem.enviadaPeloPaciente) {
                    Color.White
                } else {
                    SyncoWatchColors.TextoPrincipal
                }
            )
        }
    }
}


// PREVIEW

@Preview(showBackground = true)
@Composable
fun PatientMessagesPreview() {

    SyncoWatchTheme {
        PatientMessages(onVoltar = {})
    }
}