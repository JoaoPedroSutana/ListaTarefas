package com.example.listatarefas

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.example.listatarefas.data.TarefaDaoSQLite
import com.example.listatarefas.databinding.ListaBinding
import com.example.listatarefas.model.Tarefa
import com.example.listatarefas.notifications.TarefaLembreteAgendador
import com.example.listatarefas.ui.TarefaAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ListaBinding
    private lateinit var tarefaDao: TarefaDaoSQLite
    private lateinit var tarefaAdapter: TarefaAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ListaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ajustarPaddingBarrasSistema()
        tarefaDao = TarefaDaoSQLite(this)
        configurarLista()

        binding.btnAdicionar.setOnClickListener {
            abrirCadastro()
        }

        binding.btnRegistro.setOnClickListener {
            abrirRegistro()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::tarefaDao.isInitialized && ::tarefaAdapter.isInitialized) {
            carregarTarefas()
            tarefaDao.listarTodas().forEach { tarefa ->
                TarefaLembreteAgendador.garantirAgendamento(this, tarefa)
            }
        }
    }

    private fun ajustarPaddingBarrasSistema() {
        val paddingEsquerdoInicial = binding.root.paddingLeft
        val paddingSuperiorInicial = binding.root.paddingTop
        val paddingDireitoInicial = binding.root.paddingRight
        val paddingInferiorInicial = binding.root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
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

    private fun configurarLista() {
        tarefaAdapter = TarefaAdapter(
            aoMarcarConcluida = ::marcarConcluida,
            aoEditar = { tarefa -> abrirCadastro(tarefa) },
            aoExcluir = ::confirmarExclusao
        )
        binding.recyclerView.adapter = tarefaAdapter
    }

    private fun carregarTarefas() {
        val tarefas = tarefaDao.listarParaTelaPrincipal()
        tarefaAdapter.atualizarTarefas(tarefas)
        binding.txtListaVazia.isVisible = tarefas.isEmpty()
        binding.recyclerView.isVisible = tarefas.isNotEmpty()
    }

    private fun marcarConcluida(tarefa: Tarefa, concluida: Boolean) {
        val tarefaAtualizada = tarefa.copy(concluida = concluida)
        tarefaDao.atualizar(tarefaAtualizada)
        TarefaLembreteAgendador.sincronizar(
            this,
            tarefaAtualizada,
            pularOcorrenciaDeHoje = concluida && tarefa.tipo == "PERIODICA"
        )
        carregarTarefas()
    }

    private fun abrirCadastro(tarefa: Tarefa? = null) {
        val intent = Intent(this, CadastroActivity::class.java)
        tarefa?.let {
            intent.putExtra(CadastroActivity.EXTRA_TAREFA_ID, it.id)
        }
        startActivity(intent)
    }

    private fun abrirRegistro() {
        startActivity(Intent(this, RegistroActivity::class.java))
    }

    private fun confirmarExclusao(tarefa: Tarefa) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.excluir_tarefa)
            .setMessage(getString(R.string.confirmar_exclusao_tarefa, tarefa.titulo))
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.excluir) { _, _ ->
                TarefaLembreteAgendador.cancelar(this, tarefa.id)
                tarefaDao.excluir(tarefa.id)
                carregarTarefas()
            }
            .show()
    }
}
