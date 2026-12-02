package com.example.listatarefas.model

data class Tarefa(
    val id: Long = 0,
    val titulo: String,
    val tipo: String, // "PERIODICA" ou "NORMAL"
    val descricao: String? = null,
    val importante: Boolean = false,
    val notificacaoAtiva: Boolean = false,
    val agendamentoTipo: String? = null, // "DATA", "DIARIA", "DIA_MES", "DIA_SEMANA" ou "INTERVALO_DIAS"
    val agendamentoValor: String? = null,
    val horaNotificacao: String? = null,
    val concluida: Boolean = false
)
