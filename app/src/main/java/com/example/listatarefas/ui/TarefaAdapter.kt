package com.example.listatarefas.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.listatarefas.R
import com.example.listatarefas.databinding.ItemTarefaBinding
import com.example.listatarefas.model.Tarefa
import java.text.SimpleDateFormat
import java.util.Locale

class TarefaAdapter(
    private val aoMarcarConcluida: (Tarefa, Boolean) -> Unit,
    private val aoEditar: (Tarefa) -> Unit,
    private val aoExcluir: (Tarefa) -> Unit
) : RecyclerView.Adapter<TarefaAdapter.TarefaViewHolder>() {

    private val tarefas = mutableListOf<Tarefa>()

    fun atualizarTarefas(novasTarefas: List<Tarefa>) {
        tarefas.clear()
        tarefas.addAll(novasTarefas)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TarefaViewHolder {
        val binding = ItemTarefaBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TarefaViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TarefaViewHolder, position: Int) {
        holder.vincular(tarefas[position])
    }

    override fun getItemCount(): Int = tarefas.size

    inner class TarefaViewHolder(
        private val binding: ItemTarefaBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun vincular(tarefa: Tarefa) {
            binding.txtTituloTarefa.text = tarefa.titulo
            binding.imgImportanteTarefa.visibility =
                if (tarefa.importante) View.VISIBLE else View.GONE

            val detalhes = listOfNotNull(
                tarefa.descricao?.takeIf { it.isNotBlank() },
                resumoDoAgendamento(tarefa, binding.root.context)
            )
            binding.txtDescricaoTarefa.text = detalhes.joinToString(" • ")
            binding.txtDescricaoTarefa.visibility =
                if (detalhes.isEmpty()) View.GONE else View.VISIBLE

            val flags = binding.txtTituloTarefa.paintFlags
            binding.txtTituloTarefa.paintFlags = if (tarefa.concluida) {
                flags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                flags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }

            binding.checkBoxTarefa.setOnCheckedChangeListener(null)
            binding.checkBoxTarefa.isChecked = tarefa.concluida
            binding.checkBoxTarefa.setOnCheckedChangeListener { _, marcada ->
                aoMarcarConcluida(tarefa, marcada)
            }

            binding.btnExcluirTarefa.setOnClickListener {
                aoExcluir(tarefa)
            }
            binding.root.setOnClickListener {
                aoEditar(tarefa)
            }
        }
    }

    private fun resumoDoAgendamento(tarefa: Tarefa, context: android.content.Context): String? {
        val valor = tarefa.agendamentoValor ?: return null

        return when (tarefa.agendamentoTipo) {
            "DATA" -> {
                val data = runCatching {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(valor)
                }.getOrNull()
                val dataLegivel = data?.let {
                    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(it)
                } ?: valor
                context.getString(R.string.resumo_data, dataLegivel)
            }
            "DIARIA" -> context.getString(R.string.resumo_diaria)
            "DIA_MES" -> valor.toIntOrNull()?.let {
                context.getString(R.string.resumo_dia_mes, it)
            }
            "DIA_SEMANA" -> {
                val indice = valor.toIntOrNull()?.minus(1) ?: return null
                val dias = context.resources.getStringArray(R.array.dias_semana)
                dias.getOrNull(indice)?.let {
                    context.getString(R.string.resumo_dia_semana, it)
                }
            }
            "INTERVALO_DIAS" -> valor.toIntOrNull()?.let {
                context.getString(R.string.resumo_intervalo, it)
            }
            else -> null
        }
    }
}
