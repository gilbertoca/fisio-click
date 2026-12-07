package com.gilbertoca.fisio.page;

import com.gilbertoca.fisio.model.Cliente;
import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.Prontuario;
import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.service.ClienteService;
import com.gilbertoca.fisio.service.PlanoTratamentoService;
import com.gilbertoca.fisio.service.ProntuarioService;
import com.gilbertoca.fisio.service.SessaoService;
import java.util.List;
import org.apache.click.control.AbstractLink;
import org.apache.click.control.Column;
import org.apache.click.control.Form;
import org.apache.click.control.PageLink;
import org.apache.click.control.Table;
import org.apache.click.control.TablePaginator;
import org.apache.click.dataprovider.DataProvider;
import org.apache.click.extras.control.LinkDecorator;
import org.apache.click.util.Bindable;

/**
 * Painel do cliente: ficha resumida (nome, cpf, contatos, situação) e, logo
 * abaixo, TODAS as sessões dele — agendadas e atendidas (todos os estados do
 * ciclo), mais recentes primeiro. Chega aqui pela ação Visualizar da
 * listagem de clientes (ClienteViewPage).
 *
 * Ciclo Click canônico: o construtor monta os controles; onInit só prepara;
 * onGet carrega o modelo (Cliente pelo id @Bindable — abrir a tela não
 * persiste nada); onRender publica o estado de exibição (a ficha e o id
 * levado pelo botão Editar do template). A tabela de sessões usa
 * DataProvider — lê o cliente carregado no onGet no momento do render.
 *
 * Coluna de ações: um único link Visualizar por linha, SEM lógica por
 * situação — o destino (SessaoAtendimentoEditPage, a sala de atendimento) já
 * se adapta ao estado da sessão: painel de conferência (AGENDADA), registro
 * em edição (EM_ANDAMENTO) ou histórico readonly (terminais).
 */
public class ClienteSessaoViewPage extends AuthenticatedPage {

    private static final long serialVersionUID = 1L;

    /** Id do cliente em foco, vindo do Visualizar da listagem. */
    @Bindable protected Integer id;

    private final ClienteService clienteService = new ClienteService();
    private final SessaoService sessaoService = new SessaoService();
    private final ProntuarioService prontuarioService = new ProntuarioService();
    private final PlanoTratamentoService planoService = new PlanoTratamentoService();

    private final Form formTable = new Form("formTable");
    private final Table table = new Table("table");
    private final PageLink verLink = new PageLink("ver", "Visualizar", SessaoAtendimentoEditPage.class);

    /** Cliente carregado no onGet: base do painel e do provider da tabela. */
    private Cliente cliente;
    /** Prontuário permanente do cliente (null enquanto não houver dado clínico). */
    private Prontuario prontuario;
    /** Planos de tratamento do cliente, ativos primeiro. */
    private List<PlanoTratamento> planos = List.of();

    public ClienteSessaoViewPage() {
        formTable.setNoLayout(true);
        table.setShowBanner(true);
        table.setSortable(true);
        table.setPaginator(new TablePaginator(table));

        Column inicioCol = new Column("dataHoraInicio", "Data Hora Início");
        // dataHoraInicio é LocalDateTime (java.time): suportado pelo
        // Column.setFormat desde o CLK-64 — comportamento default do Click
        // no lugar do Decorator manual.
        inicioCol.setFormat("{0,date,dd/MM/yyyy HH:mm}");
        inicioCol.setSortable(true);
        table.addColumn(inicioCol);

        table.addColumn(new Column("profissional.nome", "Profissional"));
        table.addColumn(new Column("modalidade.nome", "Modalidade"));
        table.addColumn(new Column("sessaoTipo", "Tipo"));
        table.addColumn(new Column("situacao", "Situação"));

        // Ações: Visualizar (a sala, que se adapta ao estado da sessão)
        Column actionsCol = new Column("actions", "Ações");
        // Sem propriedade "actions" no Sessao: ordenar por esta coluna estouraria
        // no PropertyService (propriedade inexistente). Padrão do EditTable
        // canônico do Click: coluna de ações nunca é ordenável.
        actionsCol.setSortable(false);
        AbstractLink[] links = new AbstractLink[] { verLink };
        actionsCol.setDecorator(new LinkDecorator(table, links, "id"));
        table.addColumn(actionsCol);

        table.setDataProvider(new DataProvider<Sessao>() {
            @Override
            public List<Sessao> getData() {
                if (cliente == null) {
                    return List.of(); // id ausente/inválido: tabela vazia
                }
                return sessaoService.listarPorCliente(cliente.getId());
            }
        });

        formTable.add(table);

        // Ação como ícone + tooltip nativo (title) — modo "só imagem" do
        // AbstractLink; asset nosso em assets/images.
        verLink.setImageSrc("/assets/images/visualizar.svg");
        verLink.setTitle("Visualizar");

        addControl(verLink);
        addControl(formTable);
    }

    @Override
    public void onInit() {
        super.onInit();
        addModel("title", "Clientes");
    }

    /** Carga do modelo: o Cliente do painel (ou volta para a listagem). */
    @Override
    public void onGet() {
        super.onGet();
        if (id == null) {
            setRedirect(ClienteViewPage.class);
            return;
        }
        cliente = clienteService.get(id);
        if (cliente == null) {
            // id inexistente na URL: sem painel, sem tabela — de volta à lista
            setRedirect(ClienteViewPage.class);
            return;
        }
        prontuario = prontuarioService.getByCliente(id);
        planos = planoService.listarPorCliente(id);
    }

    @Override
    public void onRender() {
        super.onRender();
        if (cliente != null) {
            addModel("cliente", cliente);
            if (prontuario != null) {
                addModel("prontuario", prontuario);
            }
            addModel("podeEditarProntuario", Boolean.valueOf(
                    temPermissao("prontuario:editar") || temPermissao("prontuario:adicionar")));
            addModel("planos", planos);
            addModel("podeAgendarSessao", Boolean.valueOf(temPermissao("sessao:adicionar")));
            addModel("podeEditarPlano", Boolean.valueOf(temPermissao("plano_tratamento:editar")));
        }
    }

    /**
     * Permissões exigidas (AuthenticatedPage, any-of) — Fase 3: o gate de
     * acesso à página segue a matriz de permissões do módulo de segurança.
     */
    @Override
    protected String[] permissoesExigidas() {
        return new String[] { "cliente:visualizar" };
    }
}
