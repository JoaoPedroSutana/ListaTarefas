package com.example.listatarefas.notifications

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.listatarefas.data.TarefaDaoSQLite

class TarefaNotificacaoWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        val tarefaId = inputData.getLong(CHAVE_TAREFA_ID, 0L)
        val instanteAgendado = inputData.getLong(CHAVE_DISPARO, 0L)
        if (tarefaId <= 0L) return Result.failure()

        val tarefaDao = TarefaDaoSQLite(applicationContext)
        val tarefa = tarefaDao.buscarPorId(tarefaId) ?: return Result.success()
        if (tarefa.agendamentoTipo.isNullOrBlank()) {
            return Result.success()
        }
        if (!tarefa.notificacaoAtiva && tarefa.tipo != TIPO_PERIODICA) {
            return Result.success()
        }

        if (tarefa.concluida && tarefa.tipo != TIPO_PERIODICA) {
            return Result.success()
        }

        val tarefaAtualizada = if (tarefa.concluida) {
            tarefa.copy(concluida = false).also { tarefaDao.atualizar(it) }
        } else {
            tarefa
        }

        if (tarefaAtualizada.notificacaoAtiva) {
            TarefaNotificacaoHelper.mostrar(applicationContext, tarefaAtualizada)
        }
        TarefaLembreteAgendador.agendarProximaOcorrencia(
            applicationContext,
            tarefaAtualizada,
            instanteAgendado.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
        return Result.success()
    }

    companion object {
        const val CHAVE_TAREFA_ID = "tarefa_id"
        const val CHAVE_DISPARO = "disparo_agendado"
        private const val TIPO_PERIODICA = "PERIODICA"
    }
}
