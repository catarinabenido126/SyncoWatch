
package com.syncowatch.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syncowatch.app.ui.SyncoWatchColors

// =====================================================
// GESTÃO DOS CUIDADORES
// =====================================================

@Composable
fun PatientCaregivers(
    onVoltar: () -> Unit
) {
    var ecraAtual by rememberSaveable {
        mutableStateOf("cuidadores")
    }

    when (ecraAtual) {
        "cuidadores" -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SyncoWatchColors.Fundo)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(20.dp))

                TextButton(onClick = onVoltar) {
                    Text(
                        "‹ Voltar",
                        color = SyncoWatchColors.AzulPetroleo
                    )
                }

                Spacer(Modifier.height(15.dp))

                Text(
                    "O meu cuidador",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = SyncoWatchColors.AzulPetroleo
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "Associe um cuidador para acompanhar a sua " +
                            "monitorização e receber os seus alertas.",
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = SyncoWatchColors.TextoSecundario
                )

                Spacer(Modifier.height(25.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SyncoWatchColors.AzulClaro
                ) {
                    Text(
                        "Pode associar um cuidador para receber os " +
                                "alertas e acompanhar a sua monitorização. " +
                                "Só pode existir um cuidador ativo de cada vez.",
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = SyncoWatchColors.AzulPetroleo
                    )
                }

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = {
                        ecraAtual = "adicionar"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SyncoWatchColors.AzulPetroleo
                    )
                ) {
                    Text(
                        "+ Adicionar cuidador",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(30.dp))

                CaregiverSectionTitle("Cuidador associado")

                PatientCaregiverCard(
                    titulo = "Nenhum cuidador associado",
                    descricao = "Adicione o seu cuidador para " +
                            "concluir a configuração inicial."
                )

                Spacer(Modifier.height(28.dp))

                CaregiverSectionTitle("Associação pendente")

                PatientCaregiverCard(
                    titulo = "Sem associações pendentes",
                    descricao = "Quando iniciar a associação " +
                            "de um cuidador, poderá acompanhar " +
                            "o respetivo estado nesta secção."
                )

                Spacer(Modifier.height(28.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SyncoWatchColors.AzulClaro
                ) {
                    Text(
                        "A substituição do cuidador ainda não " +
                                "está disponível nesta versão. " +
                                "A associação atual não será alterada " +
                                "a partir deste ecrã.",
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = SyncoWatchColors.AzulPetroleo
                    )
                }

                Spacer(Modifier.height(30.dp))
            }
        }

        "adicionar" -> {
            PatientAddCaregiver(
                onVoltar = {
                    ecraAtual = "cuidadores"
                }
            )
        }
    }
}

// =====================================================
// ADICIONAR CUIDADOR
// =====================================================

@Composable
private fun PatientAddCaregiver(
    onVoltar: () -> Unit
) {
    var nomeCompleto by rememberSaveable {
        mutableStateOf("")
    }

    var telefone by rememberSaveable {
        mutableStateOf("")
    }

    var relacao by rememberSaveable {
        mutableStateOf("")
    }

    var mostrarResumo by rememberSaveable {
        mutableStateOf(false)
    }

    val nomeValido =
        nomeCompleto.trim().isNotBlank()

    val telefoneLimpo =
        telefone.filter { it.isDigit() }

    val telefoneValido =
        telefoneLimpo.length in 9..15

    val relacaoValida =
        relacao.isNotBlank()

    val formularioValido =
        nomeValido && telefoneValido && relacaoValida

    val relacoesDisponiveis = listOf(
        "Mãe",
        "Pai",
        "Filha",
        "Filho",
        "Irmã",
        "Irmão",
        "Esposa",
        "Marido",
        "Companheira",
        "Companheiro",
        "Amiga",
        "Amigo",
        "Outro"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(20.dp))

        TextButton(
            onClick = {
                if (mostrarResumo) {
                    mostrarResumo = false
                } else {
                    onVoltar()
                }
            }
        ) {
            Text(
                "‹ Voltar",
                color = SyncoWatchColors.AzulPetroleo
            )
        }

        Spacer(Modifier.height(15.dp))

        Text(
            if (mostrarResumo) {
                "Confirmar cuidador"
            } else {
                "Adicionar cuidador"
            },
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(10.dp))

        Text(
            if (mostrarResumo) {
                "Confirme os dados antes de iniciar " +
                        "o processo de associação."
            } else {
                "Introduza os dados da pessoa que pretende " +
                        "associar como cuidador e contacto de emergência."
            },
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(25.dp))

        if (!mostrarResumo) {

            // ---------------------------------------------
            // FORMULÁRIO
            // ---------------------------------------------

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = SyncoWatchColors.Branco
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        "Dados do cuidador",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SyncoWatchColors.AzulPetroleo
                    )

                    Spacer(Modifier.height(20.dp))

                    Text(
                        "Nome completo",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SyncoWatchColors.TextoPrincipal
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = nomeCompleto,
                        onValueChange = {
                            nomeCompleto = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Nome completo do cuidador")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Spacer(Modifier.height(20.dp))

                    Text(
                        "Número de telefone",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SyncoWatchColors.TextoPrincipal
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = telefone,
                        onValueChange = {
                            telefone = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Ex.: 912345678")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Introduza um número de contacto válido.",
                        fontSize = 12.sp,
                        color = SyncoWatchColors.TextoSecundario
                    )

                    Spacer(Modifier.height(22.dp))

                    Text(
                        "Relação com o paciente",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SyncoWatchColors.TextoPrincipal
                    )

                    Spacer(Modifier.height(10.dp))

                    relacoesDisponiveis.chunked(3).forEach { grupo ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.spacedBy(6.dp)
                        ) {
                            grupo.forEach { opcao ->
                                FilterChip(
                                    selected = relacao == opcao,
                                    onClick = {
                                        relacao = opcao
                                    },
                                    label = {
                                        Text(
                                            opcao,
                                            fontSize = 11.sp
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = SyncoWatchColors.AzulClaro
            ) {
                Text(
                    "Após confirmar os dados, o servidor " +
                            "irá verificar de forma segura se " +
                            "o cuidador já possui uma conta. " +
                            "A relação indicada ficará associada " +
                            "apenas a este paciente.",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = SyncoWatchColors.AzulPetroleo
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    mostrarResumo = true
                },
                enabled = formularioValido,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyncoWatchColors.AzulPetroleo
                )
            ) {
                Text(
                    "Continuar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

        } else {

            // ---------------------------------------------
            // CONFIRMAÇÃO DOS DADOS
            // ---------------------------------------------

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = SyncoWatchColors.Branco
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        "Dados introduzidos",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SyncoWatchColors.AzulPetroleo
                    )

                    Spacer(Modifier.height(18.dp))

                    InvitationField(
                        "Nome completo",
                        nomeCompleto.trim()
                    )

                    Spacer(Modifier.height(14.dp))

                    InvitationField(
                        "Telefone",
                        telefone.trim()
                    )

                    Spacer(Modifier.height(14.dp))

                    InvitationField(
                        "Relação",
                        relacao
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "O que acontece a seguir?",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(14.dp))

            CaregiverInfoCard(
                titulo = "Se o cuidador já tiver conta",
                descricao = "Será disponibilizado um código temporário " +
                        "de oito dígitos, válido por sete dias. " +
                        "O cuidador deverá iniciar sessão e " +
                        "introduzir o código em «Adicionar paciente»."
            )

            Spacer(Modifier.height(14.dp))

            CaregiverInfoCard(
                titulo = "Se o cuidador ainda não tiver conta",
                descricao = "Será criada uma conta com nome de utilizador " +
                        "e palavra-passe temporária. No primeiro " +
                        "acesso, o cuidador terá de alterar a " +
                        "palavra-passe antes de utilizar a aplicação."
            )

            Spacer(Modifier.height(20.dp))

            OutlinedButton(
                onClick = {
                    mostrarResumo = false
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Editar dados")
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Gerar credenciais ou código")
            }

            Spacer(Modifier.height(10.dp))

            Text(
                "A associação só poderá ser iniciada " +
                        "quando a aplicação estiver ligada " +
                        "ao servidor. Ainda não foi enviado " +
                        "nenhum convite.",
                fontSize = 12.sp,
                color = SyncoWatchColors.TextoSecundario
            )
        }

        Spacer(Modifier.height(30.dp))
    }
}

// =====================================================
// CAMPO INFORMATIVO
// =====================================================

@Composable
private fun InvitationField(
    titulo: String,
    valor: String
) {
    Text(
        text = titulo,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = SyncoWatchColors.TextoSecundario
    )

    Spacer(Modifier.height(6.dp))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = SyncoWatchColors.Fundo
    ) {
        Text(
            text = valor,
            modifier = Modifier.padding(14.dp),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = SyncoWatchColors.AzulPetroleo
        )
    }
}

// =====================================================
// CARTÃO EXPLICATIVO
// =====================================================

@Composable
private fun CaregiverInfoCard(
    titulo: String,
    descricao: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = SyncoWatchColors.Branco
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                titulo,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(10.dp))

            Text(
                descricao,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = SyncoWatchColors.TextoSecundario
            )
        }
    }
}

// =====================================================
// TÍTULO DE SECÇÃO
// =====================================================

@Composable
private fun CaregiverSectionTitle(
    titulo: String
) {
    Text(
        text = titulo,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = SyncoWatchColors.AzulPetroleo
    )

    Spacer(Modifier.height(12.dp))
}

// =====================================================
// CARTÃO INFORMATIVO
// =====================================================

@Composable
private fun PatientCaregiverCard(
    titulo: String,
    descricao: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = SyncoWatchColors.Branco
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                titulo,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(8.dp))

            Text(
                descricao,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = SyncoWatchColors.TextoSecundario
            )
        }
    }
}
