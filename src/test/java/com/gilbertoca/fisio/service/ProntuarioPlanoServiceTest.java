package com.gilbertoca.fisio.service;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.Cliente;
import com.gilbertoca.fisio.model.Modalidade;
import com.gilbertoca.fisio.model.PlanoTratamento;
import com.gilbertoca.fisio.model.Profissional;
import com.gilbertoca.fisio.model.Prontuario;
import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.model.enums.PagamentoOrigem;
import com.gilbertoca.fisio.model.enums.PlanoSituacao;
import com.gilbertoca.fisio.model.enums.SessaoSituacao;
import com.gilbertoca.fisio.model.enums.SessaoTipo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Regras do prontuário permanente e do plano de tratamento (RN01, RN05 e
 * RN06): criação sob demanda, diagnóstico obrigatório para concluir a
 * avaliação, vínculo sessão↔plano e consumo do pacote (realizadas + faltas).
 */
public class ProntuarioPlanoServiceTest {

    private static Integer clienteId;
    private static Integer outroClienteId;
    private static Integer clienteSoProntuarioId;
    private static Integer profissionalId;
    private static Integer modalidadeId;
    private static Integer procedimentoId;

    private final ProntuarioService prontuarioService = new ProntuarioService();
    private final PlanoTratamentoService planoService = new PlanoTratamentoService();
    private final SessaoService sessaoService = new SessaoService();

    @BeforeClass
    public static void setUp() {
        String jdbcUrl = "jdbc:h2:mem:fisio_prontuario_plano_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
        DataSourceManager.initialize(jdbcUrl, "sa", "", "org.h2.Driver");
        DataSourceManager.runMigrations();

        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            clienteId = conn.createQuery(
                    "INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, cliente_situacao) "
                    + "VALUES ('Paciente Prontuário', '11122233344', '1990-01-01', '86999990001', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);
            outroClienteId = conn.createQuery(
                    "INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, cliente_situacao) "
                    + "VALUES ('Outro Paciente', '55566677788', '1991-02-02', '86999990002', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);
            clienteSoProntuarioId = conn.createQuery(
                    "INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, cliente_situacao) "
                    + "VALUES ('Paciente Sem Plano', '99988877766', '1992-03-03', '86999990003', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);
            profissionalId = conn.createQuery(
                    "INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) "
                    + "VALUES ('Dra. Plano', '12345678901', '1980-01-01', 'plano@fisioclin.com', '8688888001', 'CREFITO-1-F', 'CREFITO-3')", true)
                    .executeUpdate().getKey(Integer.class);
            modalidadeId = conn.createQuery(
                    "INSERT INTO fisio.modalidade (nome, valor_base) VALUES ('Fisioterapia Motora', 120.00)", true)
                    .executeUpdate().getKey(Integer.class);
            procedimentoId = conn.createQuery(
                    "INSERT INTO fisio.procedimento (modalidade_id, nome, procedimento_situacao) "
                    + "VALUES (:modalidadeId, 'Conduta do plano', 'ATIVO')", true)
                    .addParameter("modalidadeId", modalidadeId)
                    .executeUpdate().getKey(Integer.class);
            conn.commit();
        }
    }

    @AfterClass
    public static void tearDown() {
        DataSourceManager.shutdown();
    }

    @Test
    public void deveCriarProntuarioSobDemandaEArmazenarAlertas() {
        Cliente cliente = cliente(clienteSoProntuarioId);

        // Formulário vazio não persiste nada (RN05).
        Prontuario vazio = new Prontuario();
        vazio.setCliente(cliente);
        assertNull(prontuarioService.salvar(vazio));
        assertNull(prontuarioService.getByCliente(clienteSoProntuarioId));

        Prontuario dados = new Prontuario();
        dados.setCliente(cliente);
        dados.setAlergias("Dipirona");
        dados.setMedicamentosUso("Losartana 50mg");
        Prontuario salvo = prontuarioService.salvar(dados);

        assertNotNull(salvo);
        assertNotNull(salvo.getId());
        assertEquals("Dipirona", salvo.getAlergias());
        assertTrue(salvo.temAlertas());
    }

    @Test
    public void deveCriarPlanoComProntuarioSobDemanda() {
        PlanoTratamento plano = novoPlano(outroClienteId, "Lombalgia", 10);
        plano.setDiagnosticoFuncional("Dor lombar L4-L5");

        PlanoTratamento criado = planoService.criar(plano);

        assertNotNull(criado.getId());
        assertEquals(PlanoSituacao.ATIVO, criado.getSituacao());
        assertEquals("Lombalgia", criado.getTitulo());
        assertNotNull("O plano exige prontuário, criado sob demanda.", criado.getProntuarioId());
        assertNotNull(prontuarioService.getByCliente(outroClienteId));
        assertEquals(10, criado.getSaldo().intValue());
    }

    @Test
    public void deveBloquearFinalizacaoDeAvaliacaoSemPlano() {
        Sessao avaliacao = novaSessao(SessaoTipo.AVALIACAO, SessaoSituacao.AGENDADA,
                LocalDate.now().atTime(8, 0), null);
        Integer avaliacaoId = persistirSessao(avaliacao);

        Sessao modelo = new Sessao();
        modelo.setId(avaliacaoId);
        modelo.setRegistroConduta("Avaliação inicial realizada");

        try {
            sessaoService.finalizarAtendimento(modelo);
            fail("RN01: avaliação sem plano não pode ser concluída.");
        } catch (IllegalStateException ex) {
            assertTrue(ex.getMessage().toLowerCase().contains("plano"));
        }
    }

    @Test
    public void deveVincularPlanoEFinalizarAvaliacaoComDiagnostico() {
        PlanoTratamento plano = planoService.criar(novoPlano(clienteId, "Reabilitação joelho", 8));

        Sessao avaliacao = novaSessao(SessaoTipo.AVALIACAO, SessaoSituacao.AGENDADA,
                LocalDate.now().atTime(9, 0), plano.getId());
        Integer avaliacaoId = persistirSessao(avaliacao);

        Sessao modelo = new Sessao();
        modelo.setId(avaliacaoId);
        modelo.setRegistroConduta("Testes funcionais e plano definido");
        modelo.incluirProcedimento(procedimentoId);

        Sessao finalizada = sessaoService.finalizarAtendimento(modelo);

        assertEquals(SessaoSituacao.REALIZADA, finalizada.getSituacao());
        assertEquals(plano.getId(), finalizada.getPlanoId());
        assertEquals("Reabilitação joelho", finalizada.getPlano().getTitulo());
    }

    @Test
    public void deveConsumirPacoteComRealizadasEFaltas() {
        PlanoTratamento plano = planoService.criar(novoPlano(clienteId, "Pacote Pilates", 6));

        Sessao realizada = novaSessao(SessaoTipo.TRATAMENTO, SessaoSituacao.REALIZADA,
                LocalDate.now().atTime(10, 0), plano.getId());
        Sessao falta = novaSessao(SessaoTipo.TRATAMENTO, SessaoSituacao.FALTOU,
                LocalDate.now().atTime(11, 0), plano.getId());
        sessaoService.create(realizada);
        sessaoService.create(falta);

        PlanoTratamento atualizado = planoService.get(plano.getId());

        assertEquals(1, atualizado.getSessoesRealizadas().intValue());
        assertEquals(1, atualizado.getSessoesFaltas().intValue());
        assertEquals(2, atualizado.getSessoesConsumidas());
        assertEquals(4, atualizado.getSaldo().intValue());
    }

    @Test
    public void deveRecusarSessaoDePlanoDeOutroCliente() {
        PlanoTratamento plano = planoService.criar(novoPlano(clienteId, "Plano do cliente A", 5));

        Sessao deOutro = novaSessao(SessaoTipo.TRATAMENTO, SessaoSituacao.AGENDADA,
                LocalDate.now().atTime(12, 0), plano.getId());
        deOutro.setCliente(cliente(outroClienteId));

        try {
            sessaoService.create(deOutro);
            fail("O plano pertence a outro cliente.");
        } catch (IllegalStateException ex) {
            assertTrue(ex.getMessage().contains("outro cliente"));
        }
    }

    @Test
    public void deveEncerrarPlanoComoAltaClinica() {
        PlanoTratamento plano = planoService.criar(novoPlano(clienteId, "Ciclo a encerrar", 4));

        PlanoTratamento encerrado = planoService.encerrar(plano.getId(), PlanoSituacao.CONCLUIDO);

        assertEquals(PlanoSituacao.CONCLUIDO, encerrado.getSituacao());
        assertNotNull(encerrado.getDtFim());
        assertFalse(encerrado.isAtivo());
    }

    @Test
    public void deveAgendarLoteVinculadoAoPlanoERespeitarSaldo() {
        PlanoTratamento plano = planoService.criar(novoPlano(clienteId, "Pacote em lote", 10));
        LocalDate primeira = LocalDate.of(2031, 3, 3); // segunda-feira
        List<Sessao> lote = List.of(
                sessaoDoPlano(plano, primeira.atTime(18, 0)),
                sessaoDoPlano(plano, primeira.plusDays(2).atTime(18, 0)),
                sessaoDoPlano(plano, primeira.plusDays(7).atTime(18, 0)));

        sessaoService.agendarLote(plano.getId(), lote);

        PlanoTratamento atualizado = planoService.get(plano.getId());
        assertEquals("As três sessões do lote entram como agendadas.",
                3, atualizado.getSessoesAgendadas().intValue());
        assertEquals(0, atualizado.getSessoesConsumidas());
        assertEquals("10 previstas - 3 agendadas = 7 disponíveis.",
                7, atualizado.getSaldoParaAgendar().intValue());

        List<Sessao> doPlano = sessaoService.listarPorCliente(clienteId).stream()
                .filter(s -> plano.getId().equals(s.getPlanoId()))
                .toList();
        assertEquals(3, doPlano.size());
        assertTrue(doPlano.stream().allMatch(s -> s.getSituacao() == SessaoSituacao.AGENDADA
                && s.getSessaoTipo() == SessaoTipo.TRATAMENTO));
    }

    @Test
    public void deveRecusarLoteAcimaDoSaldoDoPlano() {
        PlanoTratamento plano = planoService.criar(novoPlano(clienteId, "Pacote curto", 2));
        LocalDate dia = LocalDate.of(2031, 4, 7);
        List<Sessao> lote = List.of(
                sessaoDoPlano(plano, dia.atTime(8, 0)),
                sessaoDoPlano(plano, dia.atTime(9, 0)),
                sessaoDoPlano(plano, dia.atTime(10, 0)));

        try {
            sessaoService.agendarLote(plano.getId(), lote);
            fail("O lote excede as sessões previstas do plano.");
        } catch (IllegalStateException ex) {
            assertTrue(ex.getMessage().contains("apenas 2"));
        }
        assertEquals("Nada pode ser gravado quando o lote excede o saldo.",
                0, planoService.get(plano.getId()).getSessoesAgendadas().intValue());
    }

    @Test
    public void deveDesfazerOLoteInteiroQuandoUmHorarioConflita() {
        PlanoTratamento plano = planoService.criar(novoPlano(clienteId, "Pacote com conflito", 10));
        LocalDate dia = LocalDate.of(2031, 5, 5);

        // Sessão avulsa já ocupa o SEGUNDO horário do lote.
        sessaoService.create(novaSessao(SessaoTipo.TRATAMENTO, SessaoSituacao.AGENDADA,
                dia.atTime(9, 0), null));

        List<Sessao> lote = List.of(
                sessaoDoPlano(plano, dia.atTime(8, 0)),
                sessaoDoPlano(plano, dia.atTime(9, 0)));
        try {
            sessaoService.agendarLote(plano.getId(), lote);
            fail("O lote inteiro deveria falhar no conflito do segundo horário.");
        } catch (IllegalStateException ex) {
            assertTrue(ex.getMessage().contains("horário"));
        }
        assertEquals("O primeiro horário não pode ficar gravado se o lote falhou.",
                0, planoService.get(plano.getId()).getSessoesAgendadas().intValue());
    }

    // ------------------------------------------------------------------
    // Atores e modelos de apoio
    // ------------------------------------------------------------------

    private static Cliente cliente(Integer id) {
        Cliente cliente = new Cliente();
        cliente.setId(id);
        return cliente;
    }

    private static Profissional profissional() {
        Profissional profissional = new Profissional();
        profissional.setId(profissionalId);
        return profissional;
    }

    private static Modalidade modalidade() {
        Modalidade modalidade = new Modalidade();
        modalidade.setId(modalidadeId);
        return modalidade;
    }

    private static PlanoTratamento novoPlano(Integer idCliente, String titulo, int previstas) {
        PlanoTratamento plano = new PlanoTratamento();
        plano.setCliente(cliente(idCliente));
        plano.setProfissional(profissional());
        plano.setModalidade(modalidade());
        plano.setTitulo(titulo);
        plano.setDiagnosticoFuncional("Diagnóstico funcional de " + titulo);
        plano.setSessoesPrevistas(previstas);
        return plano;
    }

    /** Insere a sessão direto (com plano_id) e devolve o id gerado. */
    private static Integer persistirSessao(Sessao sessao) {
        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            Integer id = conn.createQuery(
                    "INSERT INTO fisio.sessao (cliente_id, profissional_id, modalidade_id, plano_id, "
                    + "dt_hora_inicio, dt_hora_fim, sessao_tipo, pagamento_origem, sessao_situacao) "
                    + "VALUES (:clienteId, :profissionalId, :modalidadeId, :planoId, "
                    + ":inicio, :fim, :tipo, :origem, :situacao)", true)
                    .addParameter("clienteId", sessao.getClienteId())
                    .addParameter("profissionalId", sessao.getProfissionalId())
                    .addParameter("modalidadeId", sessao.getModalidadeId())
                    .addParameter("planoId", sessao.getPlanoId())
                    .addParameter("inicio", sessao.getDataHoraInicio())
                    .addParameter("fim", sessao.getDataHoraFim())
                    .addParameter("tipo", sessao.getSessaoTipo().name())
                    .addParameter("origem", sessao.getPagamentoOrigem().name())
                    .addParameter("situacao", sessao.getSituacao().name())
                    .executeUpdate().getKey(Integer.class);
            conn.commit();
            return id;
        }
    }

    /** Sessão de tratamento do lote: já vinculada ao plano, como na tela. */
    private static Sessao sessaoDoPlano(PlanoTratamento plano, LocalDateTime inicio) {
        Sessao sessao = new Sessao();
        sessao.setCliente(cliente(plano.getClienteId()));
        sessao.setProfissional(profissional());
        sessao.setModalidade(modalidade());
        sessao.setPlano(plano);
        sessao.setDataHoraInicio(inicio);
        sessao.setDataHoraFim(inicio.plusMinutes(50));
        sessao.setSessaoTipo(SessaoTipo.TRATAMENTO);
        sessao.setPagamentoOrigem(PagamentoOrigem.PARTICULAR);
        sessao.setSituacao(SessaoSituacao.AGENDADA);
        return sessao;
    }

    private static Sessao novaSessao(SessaoTipo tipo, SessaoSituacao situacao,
            LocalDateTime inicio, Integer planoId) {
        Sessao sessao = new Sessao();
        sessao.setCliente(cliente(clienteId));
        sessao.setProfissional(profissional());
        sessao.setModalidade(modalidade());
        sessao.setSessaoTipo(tipo);
        sessao.setPagamentoOrigem(PagamentoOrigem.PARTICULAR);
        sessao.setSituacao(situacao);
        sessao.setDataHoraInicio(inicio);
        sessao.setDataHoraFim(inicio.plusHours(1));
        if (planoId != null) {
            PlanoTratamento plano = new PlanoTratamento();
            plano.setId(planoId);
            sessao.setPlano(plano);
        }
        return sessao;
    }
}
