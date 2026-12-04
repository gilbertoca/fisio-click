package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.Cliente;
import com.gilbertoca.fisio.model.Prontuario;
import com.gilbertoca.fisio.service.ClienteService;
import com.gilbertoca.fisio.service.ProntuarioService;
import java.util.HashMap;
import java.util.Map;
import org.apache.click.control.Form;
import org.apache.click.control.HiddenField;
import org.apache.click.control.Submit;
import org.apache.click.control.TextArea;
import org.apache.click.util.Bindable;

/**
 * Prontuário permanente do cliente (anamnese/condições de base): alergias,
 * medicamentos de uso contínuo, comorbidades, histórico cirúrgico e
 * observações. É a identidade clínica que sobrevive aos ciclos de tratamento
 * e alimenta o banner de alerta da sala de atendimento.
 *
 * Chega aqui pelo painel do cliente ou pela própria sala (link "Editar
 * prontuário"/"Registrar alergias"). O registro é criado sob demanda (RN05):
 * salvar um formulário totalmente vazio não persiste nada.
 */
public class ProntuarioEditPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    @Bindable protected Integer clienteId;
    @Bindable protected Integer sessaoId;

    private final HiddenField clienteIdField = new HiddenField("clienteId", Integer.class);
    private final HiddenField sessaoIdField = new HiddenField("sessaoId", Integer.class);
    private final Form form = new Form("form");

    private final TextArea alergias = new TextArea("alergias", "Alergias:", false);
    private final TextArea medicamentosUso = new TextArea("medicamentosUso", "Medicamentos de uso contínuo:", false);
    private final TextArea comorbidades = new TextArea("comorbidades", "Comorbidades (hipertensão, diabetes, cardiopatias...):", false);
    private final TextArea historicoCirurgico = new TextArea("historicoCirurgico", "Histórico cirúrgico:", false);
    private final TextArea observacoesGerais = new TextArea("observacoesGerais", "Observações gerais:", false);

    private final ClienteService clienteService = new ClienteService();
    private final ProntuarioService prontuarioService = new ProntuarioService();

    private Cliente cliente;
    private Prontuario prontuario;

    public ProntuarioEditPage() {
        form.setNoLayout(true);
        form.add(clienteIdField);
        form.add(sessaoIdField);
        form.add(alergias);
        form.add(medicamentosUso);
        form.add(comorbidades);
        form.add(historicoCirurgico);
        form.add(observacoesGerais);
        form.add(new Submit("salvar", "Salvar", this, "onSalvarClick"));
        form.add(new Submit("cancelar", "Cancelar", this, "onCancelClick"));

        alergias.setCols(60);
        alergias.setRows(3);
        medicamentosUso.setCols(60);
        medicamentosUso.setRows(3);
        comorbidades.setCols(60);
        comorbidades.setRows(3);
        historicoCirurgico.setCols(60);
        historicoCirurgico.setRows(3);
        observacoesGerais.setCols(60);
        observacoesGerais.setRows(3);

        addControl(form);
    }

    @Override
    public void onInit() {
        super.onInit();
        addModel("title", "Prontuário");
    }

    @Override
    public void onGet() {
        super.onGet();
        if (clienteId == null) {
            setRedirect(ClienteViewPage.class);
            return;
        }
        cliente = clienteService.get(clienteId);
        if (cliente == null) {
            setRedirect(ClienteViewPage.class);
            return;
        }
        prontuario = prontuarioService.getByCliente(clienteId);
        clienteIdField.setValueObject(clienteId);
        sessaoIdField.setValueObject(sessaoId);
        if (prontuario != null) {
            alergias.setValue(prontuario.getAlergias());
            medicamentosUso.setValue(prontuario.getMedicamentosUso());
            comorbidades.setValue(prontuario.getComorbidades());
            historicoCirurgico.setValue(prontuario.getHistoricoCirurgico());
            observacoesGerais.setValue(prontuario.getObservacoesGerais());
        }
    }

    @Override
    public void onRender() {
        super.onRender();
        if (cliente != null) {
            addModel("cliente", cliente);
            if (prontuario != null) {
                addModel("prontuario", prontuario);
            }
        }
    }

    public boolean onSalvarClick() {
        if (!form.isValid()) {
            return true;
        }
        Integer idCliente = clienteId != null ? clienteId : (Integer) clienteIdField.getValueObject();
        if (idCliente == null) {
            form.setError("Cliente não informado.");
            return true;
        }
        // No POST o ciclo onGet não roda: recarrega o prontuário existente
        // para ATUALIZAR (e não tentar criar um segundo registro do cliente).
        if (prontuario == null) {
            prontuario = prontuarioService.getByCliente(idCliente);
        }
        if (cliente == null) {
            cliente = clienteService.get(idCliente);
        }
        try {
            Prontuario modelo = new Prontuario();
            modelo.setId(prontuario != null ? prontuario.getId() : null);
            Cliente dono = new Cliente();
            dono.setId(idCliente);
            modelo.setCliente(dono);
            modelo.setAlergias(alergias.getValue());
            modelo.setMedicamentosUso(medicamentosUso.getValue());
            modelo.setComorbidades(comorbidades.getValue());
            modelo.setHistoricoCirurgico(historicoCirurgico.getValue());
            modelo.setObservacoesGerais(observacoesGerais.getValue());
            prontuarioService.salvar(modelo);
            avisar("Prontuário atualizado.");
        } catch (RuntimeException ex) {
            form.setError(ex.getMessage());
            return true;
        }
        redirecionarDeVolta();
        return false;
    }

    public boolean onCancelClick() {
        redirecionarDeVolta();
        return false;
    }

    /** Volta para a sala quando o prontuário foi aberto de lá; senão, ao painel do cliente. */
    private void redirecionarDeVolta() {
        if (sessaoId != null) {
            Map<String, Object> params = new HashMap<>();
            params.put("id", sessaoId);
            params.put("editar", Boolean.TRUE);
            setRedirect(SessaoAtendimentoEditPage.class, params);
        } else {
            Map<String, Object> params = new HashMap<>();
            params.put("id", clienteId);
            setRedirect(ClienteSessaoViewPage.class, params);
        }
    }

    @Override
    protected String[] permissoesExigidas() {
        return new String[] { "prontuario:adicionar", "prontuario:editar" };
    }
}
