package com.example.listatarefas

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.example.listatarefas.data.TarefaDaoSQLite
import com.example.listatarefas.databinding.RegistroTarefasBinding
import com.example.listatarefas.model.Tarefa
import com.example.listatarefas.notifications.TarefaLembreteAgendador
import com.example.listatarefas.ui.TarefaAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class RegistroActivity : AppCompatActivity() {

    private lateinit var binding: RegistroTarefasBinding
    private lateinit var tarefaDao: TarefaDaoSQLite
    private lateinit var tarefaAdapter: TarefaAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = RegistroTarefasBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ajustarPaddingBarrasSistema()
        tarefaDao = TarefaDaoSQLite(this)
        tarefaAdapter = TarefaAdapter(
            aoMarcarConcluida = ::marcarConcluida,
            aoEditar = ::abrirCadastro,
            aoExcluir = ::confirmarExclusao
        )
        binding.recyclerViewRegistro.adapter = tarefaAdapter
    }

    override fun onResume() {
        super.onResume()
        carregarTarefasConcluidas()
    }

    private fun ajustarPaddingBarrasSistema() {
        val paddingEsquerdoInicial = binding.registroRoot.paddingLeft
        val paddingSuperiorInicial = binding.registroRoot.paddingTop
        val paddingDireitoInicial = binding.registroRoot.paddingRight
        val paddingInferiorInicial = binding.registroRoot.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.registroRoot) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                paddingEsquerdoInicial + systemBars.left,
                paddingSuperiorInicial + systemBars.top,
                paddingDireitoInicial + systemBars.right,
                paddingInferiorInicial + systemBars.bottom
            )
            insets
        }
    }

    private fun carregarTarefasConcluidas() {
        val tarefas = tarefaDao.listarConcluidas()
        tarefaAdapter.atualizarTarefas(tarefas)
        binding.txtRegistroVazio.isVisible = tarefas.isEmpty()
        binding.recyclerViewRegistro.isVisible = tarefas.isNotEmpty()
    }

    private fun marcarConcluida(tarefa: Tarefa, concluida: Boolean) {
        val tarefaAtualizada = tarefa.copy(concluida = concluida)
        tarefaDao.atualizar(tarefaAtualizada)
        TarefaLembreteAgendador.sincronizar(this, tarefaAtualizada)
        carregarTarefasConcluidas()
    }

    private fun abrirCadastro(tarefa: Tarefa) {
        startActivity(
            Intent(this, CadastroActivity::class.java).apply {
                putExtra(CadastroActivity.EXTRA_TAREFA_ID, tarefa.id)
            }
        )
    }

    private fun confirmarExclusao(tarefa: Tarefa) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.excluir_tarefa)
            .setMessage(getString(R.string.confirmar_exclusao_tarefa, tarefa.titulo))
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.excluir) { _, _ ->
                TarefaLembreteAgendador.cancelar(this, tarefa.id)
                tarefaDao.excluir(tarefa.id)
                carregarTarefasConcluidas()
            }
            .show()
    }
}
