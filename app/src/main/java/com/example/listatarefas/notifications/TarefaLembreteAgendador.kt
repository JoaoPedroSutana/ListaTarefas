package com.example.listatarefas.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.listatarefas.model.Tarefa
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

object TarefaLembreteAgendador {

    private const val HORA_PADRAO = "09:00"
    private const val TIPO_PERIODICA = "PERIODICA"
    private const val TIPO_DATA = "DATA"
    private const val TIPO_DIARIA = "DIARIA"
    private const val TIPO_DIA_MES = "DIA_MES"
    private const val TIPO_DIA_SEMANA = "DIA_SEMANA"
    private const val TIPO_INTERVALO_DIAS = "INTERVALO_DIAS"

    fun sincronizar(
        context: Context,
        tarefa: Tarefa,
        pularOcorrenciaDeHoje: Boolean = false
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!deveAgendar(tarefa)) {
            workManager.cancelUniqueWork(nomeDoTrabalho(tarefa.id))
            return
        }

        val agora = System.currentTimeMillis()
        val primeiroDisparo = calcularPrimeiraOcorrencia(tarefa, agora)
        val proximoDisparo = if (
            pularOcorrenciaDeHoje &&
            tarefa.tipo == TIPO_PERIODICA &&
            tarefa.concluida &&
            primeiroDisparo != null &&
            mesmoDia(primeiroDisparo, agora)
        ) {
            calcularProximaOcorrencia(tarefa, primeiroDisparo, agora)
        } else {
            primeiroDisparo
        }
        if (proximoDisparo == null) {
            workManager.cancelUniqueWork(nomeDoTrabalho(tarefa.id))
            return
        }

        workManager.enqueueUniqueWork(
            nomeDoTrabalho(tarefa.id),
            ExistingWorkPolicy.REPLACE,
            criarSolicitacao(tarefa, proximoDisparo, agora)
        )
    }

    fun garantirAgendamento(context: Context, tarefa: Tarefa) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!deveAgendar(tarefa)) {
            workManager.cancelUniqueWork(nomeDoTrabalho(tarefa.id))
            return
        }

        val agora = System.currentTimeMillis()
        val proximoDisparo = calcularPrimeiraOcorrencia(tarefa, agora) ?: return
        workManager.enqueueUniqueWork(
            nomeDoTrabalho(tarefa.id),
            ExistingWorkPolicy.KEEP,
            criarSolicitacao(tarefa, proximoDisparo, agora)
        )
    }

    fun cancelar(context: Context, tarefaId: Long) {
        if (tarefaId > 0L) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(nomeDoTrabalho(tarefaId))
        }
    }

    fun agendarProximaOcorrencia(
        context: Context,
        tarefa: Tarefa,
        instanteAnterior: Long
    ) {
        if (!deveAgendar(tarefa) || tarefa.agendamentoTipo == TIPO_DATA) return

        val agora = System.currentTimeMillis()
        val proximoDisparo =
            calcularProximaOcorrencia(tarefa, instanteAnterior, agora) ?: return
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            nomeDoTrabalho(tarefa.id),
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            criarSolicitacao(tarefa, proximoDisparo, agora)
        )
    }

    private fun deveAgendar(tarefa: Tarefa): Boolean {
        return tarefa.id > 0L &&
            (tarefa.notificacaoAtiva || tarefa.tipo == TIPO_PERIODICA) &&
            !tarefa.agendamentoTipo.isNullOrBlank() &&
            (!tarefa.concluida || tarefa.tipo == TIPO_PERIODICA)
    }

    private fun mesmoDia(primeiroInstante: Long, segundoInstante: Long): Boolean {
        val dataPrimeira = criarCalendario(primeiroInstante)
        val dataSegunda = criarCalendario(segundoInstante)
        return dataPrimeira.get(Calendar.YEAR) == dataSegunda.get(Calendar.YEAR) &&
            dataPrimeira.get(Calendar.DAY_OF_YEAR) == dataSegunda.get(Calendar.DAY_OF_YEAR)
    }

    private fun nomeDoTrabalho(tarefaId: Long) = "lembrete_tarefa_$tarefaId"

    private fun criarSolicitacao(
        tarefa: Tarefa,
        instanteDisparo: Long,
        agora: Long
    ) = OneTimeWorkRequestBuilder<TarefaNotificacaoWorker>()
        .setInitialDelay((instanteDisparo - agora).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .setInputData(
            workDataOf(
                TarefaNotificacaoWorker.CHAVE_TAREFA_ID to tarefa.id,
                TarefaNotificacaoWorker.CHAVE_DISPARO to instanteDisparo
            )
        )
        .build()

    private fun calcularPrimeiraOcorrencia(tarefa: Tarefa, agora: Long): Long? {
        val (hora, minuto) = lerHorario(tarefa.horaNotificacao ?: HORA_PADRAO)

        return when (tarefa.agendamentoTipo) {
            TIPO_DATA -> proximaDataEspecifica(tarefa.agendamentoValor, hora, minuto, agora)
            TIPO_DIARIA -> proximaHoraDiaria(agora, hora, minuto)
            TIPO_DIA_MES -> proximoDiaDoMes(
                tarefa.agendamentoValor?.toIntOrNull() ?: return null,
                agora,
                hora,
                minuto
            )
            TIPO_DIA_SEMANA -> proximoDiaDaSemana(
                tarefa.agendamentoValor?.toIntOrNull() ?: return null,
                agora,
                hora,
                minuto
            )
            TIPO_INTERVALO_DIAS -> {
                val intervalo = tarefa.agendamentoValor?.toIntOrNull() ?: return null
                if (intervalo < 1) return null
                criarCalendario(agora).apply {
                    add(Calendar.DAY_OF_MONTH, intervalo)
                    definirHora(this, hora, minuto)
                }.timeInMillis
            }
            else -> null
        }
    }

    private fun calcularProximaOcorrencia(
        tarefa: Tarefa,
        instanteAnterior: Long,
        agora: Long
    ): Long? {
        val (hora, minuto) = lerHorario(tarefa.horaNotificacao ?: HORA_PADRAO)
        val tipo = tarefa.agendamentoTipo
        if (tipo == null || tipo == TIPO_DATA) return null

        fun calcularProxima(referencia: Long): Long? {
            return when (tipo) {
                TIPO_DIARIA -> criarCalendario(referencia).apply {
                    add(Calendar.DAY_OF_MONTH, 1)
                    definirHora(this, hora, minuto)
                }.timeInMillis
                TIPO_DIA_MES -> {
                    val dia = tarefa.agendamentoValor?.toIntOrNull() ?: return null
                    proximoDiaDoMesDepoisDe(dia, referencia, hora, minuto)
                }
                TIPO_DIA_SEMANA -> {
                    val dia = tarefa.agendamentoValor?.toIntOrNull() ?: return null
                    if (dia !in 1..7) return null
                    criarCalendario(referencia).apply {
                        add(Calendar.DAY_OF_MONTH, 7)
                        definirHora(this, hora, minuto)
                    }.timeInMillis
                }
                TIPO_INTERVALO_DIAS -> {
                    val intervalo = tarefa.agendamentoValor?.toIntOrNull() ?: return null
                    if (intervalo < 1) return null
                    criarCalendario(referencia).apply {
                        add(Calendar.DAY_OF_MONTH, intervalo)
                        definirHora(this, hora, minuto)
                    }.timeInMillis
                }
                else -> return null
            }
        }

        var proximoDisparo = calcularProxima(instanteAnterior) ?: return null
        // Pula horários que já passaram, por exemplo depois de o celular ficar desligado.
        while (proximoDisparo <= agora) {
            proximoDisparo = calcularProxima(proximoDisparo) ?: return null
        }
        return proximoDisparo
    }

    private fun proximaHoraDiaria(agora: Long, hora: Int, minuto: Int): Long {
        val proximaData = criarCalendario(agora)
        definirHora(proximaData, hora, minuto)
        if (proximaData.timeInMillis <= agora) {
            proximaData.add(Calendar.DAY_OF_MONTH, 1)
        }
        return proximaData.timeInMillis
    }

    private fun proximaDataEspecifica(
        valor: String?,
        hora: Int,
        minuto: Int,
        agora: Long
    ): Long? {
        val data = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(valor)
        }.getOrNull() ?: return null

        val proximaData = Calendar.getInstance().apply {
            time = data
            definirHora(this, hora, minuto)
        }
        return proximaData.timeInMillis.takeIf { it > agora }
    }

    private fun proximoDiaDoMes(
        diaDoMes: Int,
        agora: Long,
        hora: Int,
        minuto: Int
    ): Long? {
        if (diaDoMes !in 1..31) return null
        var candidato = dataNoMes(criarCalendario(agora), diaDoMes, hora, minuto)
        if (candidato.timeInMillis <= agora) {
            val proximoMes = criarCalendario(agora).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
            }
            candidato = dataNoMes(proximoMes, diaDoMes, hora, minuto)
        }
        return candidato.timeInMillis
    }

    private fun proximoDiaDoMesDepoisDe(
        diaDoMes: Int,
        referencia: Long,
        hora: Int,
        minuto: Int
    ): Long? {
        if (diaDoMes !in 1..31) return null
        val proximoMes = criarCalendario(referencia).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
        }
        return dataNoMes(proximoMes, diaDoMes, hora, minuto).timeInMillis
    }

    private fun dataNoMes(
        mesBase: Calendar,
        diaDoMes: Int,
        hora: Int,
        minuto: Int
    ): Calendar {
        val resultado = mesBase.clone() as Calendar
        resultado.set(Calendar.DAY_OF_MONTH, 1)
        resultado.set(Calendar.HOUR_OF_DAY, hora)
        resultado.set(Calendar.MINUTE, minuto)
        resultado.set(Calendar.SECOND, 0)
        resultado.set(Calendar.MILLISECOND, 0)
        // Em meses curtos, usa o último dia disponível (por exemplo, dia 28 em fevereiro).
        resultado.set(
            Calendar.DAY_OF_MONTH,
            minOf(diaDoMes, resultado.getActualMaximum(Calendar.DAY_OF_MONTH))
        )
        return resultado
    }

    private fun proximoDiaDaSemana(
        diaIso: Int,
        agora: Long,
        hora: Int,
        minuto: Int
    ): Long? {
        if (diaIso !in 1..7) return null
        val proximaData = criarCalendario(agora)
        definirHora(proximaData, hora, minuto)
        // Calendar conta domingo como 1; aqui segunda-feira passa a ser 1 e domingo, 7.
        val diaHojeIso = ((proximaData.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1
        val diferenca = (diaIso - diaHojeIso + 7) % 7
        proximaData.add(Calendar.DAY_OF_MONTH, diferenca)
        if (proximaData.timeInMillis <= agora) {
            proximaData.add(Calendar.DAY_OF_MONTH, 7)
        }
        return proximaData.timeInMillis
    }

    private fun lerHorario(valor: String): Pair<Int, Int> {
        val partes = valor.split(":")
        val hora = partes.getOrNull(0)?.toIntOrNull()
        val minuto = partes.getOrNull(1)?.toIntOrNull()
        return if (hora != null && minuto != null && hora in 0..23 && minuto in 0..59) {
            hora to minuto
        } else {
            9 to 0
        }
    }

    private fun criarCalendario(millis: Long) = Calendar.getInstance().apply {
        timeInMillis = millis
    }

    private fun definirHora(calendario: Calendar, hora: Int, minuto: Int) {
        calendario.set(Calendar.HOUR_OF_DAY, hora)
        calendario.set(Calendar.MINUTE, minuto)
        calendario.set(Calendar.SECOND, 0)
        calendario.set(Calendar.MILLISECOND, 0)
    }
}
