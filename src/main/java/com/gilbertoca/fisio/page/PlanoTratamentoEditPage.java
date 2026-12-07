package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.enums.PlanoSituacao;
import com.gilbertoca.fisio.service.PlanoTratamentoService;
import java.util.HashMap;
import java.util.Map;
import org.apache.click.control.Form;
import org.apache.click.control.HiddenField;
import org.apache.click.control.Option;
import org.apache.click.control.Select;
import org.apache.click.control.Submit;
import org.apache.click.control.TextArea;
import org.apache.click.control.TextField;
import org.apache.click.util.Bindable;

/**
 * Edição do plano de tratamento (episódio clínico): título/queixa,
 * diagnóstico funcional, objetivos terapêuticos, número de sessões previstas
 * e situação.
 *
 * Chega aqui pelo painel do cliente (card "Planos de tratamento") ou pela
 * sala de atendimento. Só plano ATIVO é editável — o encerramento é uma
 * mudança de situação para CONCLUIDO (alta) ou INTERROMPIDO (abandono), e o
 * service grava a data de fim automaticamente.
 *
 * Os vínculos clínicos (cliente, profissional e modalidade) são exibidos
 * somente leitura: o plano nasceu na avaliação com esses atores e a edição
 * posterior não deve trocar o responsável nem o pacote contratado.
 */
public class PlanoTratamentoEditPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    /** Id do plano em edição. */
    @Bindable protected Integer id;

    private final HiddenField idField = new HiddenField("id", Integer.class);
    private final Form form = new Form("form");

    private final TextField titulo = new TextField("titulo", "Título / queixa:", true);
    private final TextArea diagnostico = new TextArea("diagnosticoFuncional", "Diagnóstico funcional:", false);
    private final TextArea objetivos = new TextArea("objetivosTerapeuticos", "Objetivos terapêuticos:", false);
    private final TextField sessoesPrevistas = new TextField("sessoesPrevistas", "Sessões previstas:", false);
    private final Select situacao = new Select("situacao", "Situação:", true);

    private final PlanoTratamentoService planoService = new PlanoTratamentoService();

    /** Plano carregado no onGet (ou recarregado no POST). */
    private PlanoTratamento plano;

    public PlanoTratamentoEditPage() {
        form.setNoLayout(true);
        form.add(idField);
        form.add(titulo);
        form.add(diagnostico);
        form.add(objetivos);
        form.add(sessoesPrevistas);
        form.add(situacao);
        form.add(new Submit("salvar", "Salvar", this, "onSalvarClick"));
        form.add(new Submit("cancelar", "Cancelar", this, "onCancelClick"));

        titulo.setFocus(true);
        diagnostico.setCols(60);
        diagnostico.setRows(4);
        objetivos.setCols(60);
        objetivos.setRows(4);
        sessoesPrevistas.setSize(6);

        addControl(form);
    }

    @Override
    public void onInit() {
        super.onInit();
        addModel("title", "Plano de tratamento");

        situacao.getOptionList().clear();
        for (PlanoSituacao valor : PlanoSituacao.values()) {
            situacao.add(new Option(valor.name(), valor.toString()));
        }
    }

    @Override
    public void onGet() {
        super.onGet();
        if (id == null) {
            setRedirect(ClienteViewPage.class);
            return;
        }
        plano = planoService.get(id);
        if (plano == null) {
            setRedirect(ClienteViewPage.class);
            return;
        }
        idField.setValueObject(plano.getId());
        titulo.setValue(plano.getTitulo());
        diagnostico.setValue(plano.getDiagnosticoFuncional());
        objetivos.setValue(plano.getObjetivosTerapeuticos());
        sessoesPrevistas.setValue(plano.getSessoesPrevistas() != null
                ? plano.getSessoesPrevistas().toString() : null);
        situacao.setValue(plano.getSituacao() != null ? plano.getSituacao().name() : null);
    }

    @Override
    public void onRender() {
        super.onRender();
        if (plano != null) {
            addModel("plano", plano);
            addModel("planoEditavel", Boolean.valueOf(plano.isAtivo()));
        }
    }

    public boolean onSalvarClick() {
        if (!form.isValid()) {
            return true;
        }
        if (plano == null) {
            Integer idPlano = id != null ? id : (Integer) idField.getValueObject();
            plano = planoService.get(idPlano);
        }
        if (plano == null) {
            form.setError("Plano de tratamento não encontrado.");
            return true;
        }
        if (!plano.isAtivo()) {
            form.setError("Plano " + plano.getTitulo()
                    + " já está encerrado e não pode ser alterado.");
            return true;
        }

        Integer previstas;
        try {
            String valor = sessoesPrevistas.getValue();
            previstas = (valor == null || valor.trim().isEmpty())
                    ? null : Integer.valueOf(valor.trim());
        } catch (NumberFormatException ex) {
            form.setError("O número de sessões previstas deve ser um número inteiro.");
            return true;
        }

        PlanoSituacao novaSituacao;
        try {
            novaSituacao = PlanoSituacao.valueOf(situacao.getValue());
        } catch (RuntimeException ex) {
            form.setError("Situação inválida.");
            return true;
        }

        try {
            PlanoTratamento modelo = new PlanoTratamento();
            modelo.setId(plano.getId());
            // Vínculos clínicos fixos: o update não os altera, mas o service
            // revalida que profissional e modalidade continuam informados.
            modelo.setCliente(plano.getCliente());
            modelo.setProfissional(plano.getProfissional());
            modelo.setModalidade(plano.getModalidade());
            modelo.setTitulo(titulo.getValue());
            modelo.setDiagnosticoFuncional(diagnostico.getValue());
            modelo.setObjetivosTerapeuticos(objetivos.getValue());
            modelo.setSessoesPrevistas(previstas);
            modelo.setSituacao(novaSituacao);
            planoService.atualizar(modelo);
            avisar(novaSituacao == PlanoSituacao.ATIVO
                    ? "Plano de tratamento atualizado."
                    : "Plano de tratamento encerrado como " + novaSituacao.toString() + ".");
        } catch (RuntimeException ex) {
            form.setError("Plano de tratamento: " + ex.getMessage());
            return true;
        }
        redirecionarParaCliente();
        return false;
    }

    public boolean onCancelClick() {
        if (plano != null) {
            redirecionarParaCliente();
        } else if (id != null && planoService.get(id) != null) {
            redirecionarParaCliente();
        } else {
            setRedirect(ClienteViewPage.class);
        }
        return false;
    }

    private void redirecionarParaCliente() {
        if (plano != null && plano.getClienteId() != null) {
            Map<String, Object> params = new HashMap<>();
            params.put("id", plano.getClienteId());
            setRedirect(ClienteSessaoViewPage.class, params);
        } else {
            setRedirect(ClienteViewPage.class);
        }
    }

    @Override
    protected String[] permissoesExigidas() {
        return new String[] { "plano_tratamento:editar" };
    }
}
