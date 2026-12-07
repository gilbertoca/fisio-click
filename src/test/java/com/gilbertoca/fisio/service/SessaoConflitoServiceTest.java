package com.gilbertoca.fisio.service;

import com.gilbertoca.fisio.infra.DataSourceManager;
import com.gilbertoca.fisio.model.Cliente;
import com.gilbertoca.fisio.model.Modalidade;
import com.gilbertoca.fisio.model.Profissional;
import com.gilbertoca.fisio.model.Sessao;
import com.gilbertoca.fisio.model.enums.PagamentoOrigem;
import com.gilbertoca.fisio.model.enums.SessaoSituacao;
import com.gilbertoca.fisio.model.enums.SessaoTipo;
import java.time.LocalDateTime;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.sql2o.Connection;

import static org.junit.Assert.*;

/**
 * Conflitos de agenda além do choque por profissional: o mesmo paciente não
 * pode estar em dois atendimentos no mesmo horário, mesmo que os
 * profissionais sejam diferentes. Sessões de grupo continuam aceitando N
 * pacientes distintos no mesmo slot.
 */
public class SessaoConflitoServiceTest {

    private static Integer clienteId;
    private static Integer profissionalAId;
    private static Integer profissionalBId;
    private static Integer modalidadeId;

    private final SessaoService sessaoService = new SessaoService();

    @BeforeClass
    public static void setUp() {
        String jdbcUrl = "jdbc:h2:mem:fisio_conflito_cliente_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS FISIO;DATABASE_TO_LOWER=TRUE";
        DataSourceManager.initialize(jdbcUrl, "sa", "", "org.h2.Driver");
        DataSourceManager.runMigrations();

        try (Connection conn = DataSourceManager.getSql2o().beginTransaction()) {
            clienteId = conn.createQuery(
                    "INSERT INTO fisio.cliente (nome, cpf, dt_nascimento, telefone, cliente_situacao) "
                    + "VALUES ('Paciente Conflito', '44444444444', '1990-01-01', '86999990000', 'ATIVO')", true)
                    .executeUpdate().getKey(Integer.class);
            profissionalAId = criarProfissional(conn, "Profissional A", "55555555555", "CREFITO-A");
            profissionalBId = criarProfissional(conn, "Profissional B", "66666666666", "CREFITO-B");
            modalidadeId = conn.createQuery(
                    "INSERT INTO fisio.modalidade (nome, valor_base) VALUES ('Fisioterapia Conflito', 100.00)", true)
                    .executeUpdate().getKey(Integer.class);
            conn.commit();
        }
    }

    private static Integer criarProfissional(Connection conn, String nome, String cpf, String registro) {
        return conn.createQuery(
                "INSERT INTO fisio.profissional (nome, cpf, dt_nascimento, email, telefone, registro_numero, registro_orgao) "
                + "VALUES (:nome, :cpf, '1980-01-01', 'prof@fisioclin.com', '8688888000', :registro, 'CREFITO-3')", true)
                .addParameter("nome", nome)
                .addParameter("cpf", cpf)
                .addParameter("registro", registro)
                .executeUpdate().getKey(Integer.class);
    }

    @AfterClass
    public static void tearDown() {
        DataSourceManager.shutdown();
    }

    @Test
    public void deveBloquearMesmoClienteComProfissionaisDiferentesNoMesmoHorario() {
        LocalDateTime inicio = LocalDateTime.of(2033, 4, 4, 10, 0);
        sessaoService.create(novaSessao(profissionalAId, inicio));

        try {
            sessaoService.create(novaSessao(profissionalBId, inicio.plusMinutes(20)));
            fail("O paciente não pode estar em dois atendimentos no mesmo horário.");
        } catch (IllegalStateException ex) {
            assertTrue("A mensagem deve identificar o conflito do paciente: " + ex.getMessage(),
                    ex.getMessage().toLowerCase().contains("cliente"));
        }
    }

    @Test
    public void devePermitirMesmoClienteEmHorariosDiferentes() {
        LocalDateTime inicio = LocalDateTime.of(2033, 4, 5, 10, 0);
        sessaoService.create(novaSessao(profissionalAId, inicio));

        Sessao depois = novaSessao(profissionalBId, inicio.plusHours(2));
        sessaoService.create(depois);

        assertEquals("Sem sobreposição, o mesmo paciente pode ter outra sessão no dia.",
                1, sessaoService.listarAgendaDoProfissional(
                        profissionalBId, inicio, inicio.plusHours(3)).size());
    }

    private static Sessao novaSessao(Integer profissionalId, LocalDateTime inicio) {
        Cliente cliente = new Cliente();
        cliente.setId(clienteId);
        Profissional profissional = new Profissional();
        profissional.setId(profissionalId);
        Modalidade modalidade = new Modalidade();
        modalidade.setId(modalidadeId);

        Sessao sessao = new Sessao();
        sessao.setCliente(cliente);
        sessao.setProfissional(profissional);
        sessao.setModalidade(modalidade);
        sessao.setDataHoraInicio(inicio);
        sessao.setDataHoraFim(inicio.plusMinutes(50));
        sessao.setSessaoTipo(SessaoTipo.TRATAMENTO);
        sessao.setPagamentoOrigem(PagamentoOrigem.PARTICULAR);
        sessao.setSituacao(SessaoSituacao.AGENDADA);
        return sessao;
    }
}
