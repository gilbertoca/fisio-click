-- ============================================================================
-- FisioClin — Seed de Dados Fictícios Compatível com DDL Final + Prontuário/Plano
-- ============================================================================
-- Modalidade e Procedimento já nascem na V7.
-- Inclui Prontuário permanente, Planos de Tratamento (sem sobreposição de dados)
-- e sessões vinculadas aos respectivos planos.
-- ============================================================================

-- 3. CONVÊNIOS
INSERT INTO fisio.convenio (convenio_id, cnpj, nome) VALUES
(1, '02812468000106', 'Unimed Nacional'),
(2, '92693118000160', 'Bradesco Saúde');

-- 4. PROFISSIONAIS
INSERT INTO fisio.profissional (profissional_id, cpf, nome, dt_nascimento, email, telefone, registro_numero, registro_orgao, login) VALUES
(1, '11122233344', 'Dra. Camila Nogueira',   '1988-05-14', 'camila.fisio@fisioclin.com.br', '63999112233', '145890-F', 'CREFITO-12', 'camila.nogueira'),
(2, '22233344455', 'Dr. Rafael Mendes',     '1985-09-22', 'rafael.pilates@fisioclin.com.br','63999445566', '198432-F', 'CREFITO-12', 'rafael.mendes'),
(3, '33344455566', 'Dr. Henrique Alencar',  '1980-02-10', 'henrique.orto@fisioclin.com.br', '63999778899', '4521-TO',  'CRM-TO',     'henrique.alencar');

-- 5. CLIENTES / PACIENTES
INSERT INTO fisio.cliente (cliente_id, cpf, nome, dt_nascimento, email, telefone, convenio_id, convenio_numero, cliente_situacao) VALUES
(1, '44455566677', 'Mariana Costa Silva',    '1992-07-19', 'mariana.costa@email.com',  '63984123456', NULL, NULL,              'ATIVO'),
(2, '55566677788', 'João Pedro Oliveira',    '1979-11-03', 'joao.oliveira@email.com',  '63984654321', 1,    '0045892145001',   'ATIVO'),
(3, '66677788899', 'Beatriz Santos Rocha',   '1995-03-28', 'beatriz.rocha@email.com',  '63981112233', NULL, NULL,              'ATIVO'),
(4, '77788899900', 'Carlos Eduardo Lima',    '1968-12-15', 'carlos.lima@email.com',    '63981998877', 2,    '998877665544',    'ATIVO');

-- 6. PRONTUÁRIOS PERMANENTES (Histórico clínico de base — 1 por cliente)
INSERT INTO fisio.prontuario (
    prontuario_id, cliente_id, alergias, medicamentos_uso, comorbidades, historico_cirurgico, observacoes_gerais
) VALUES
(1, 1, 'Dipirona', 'Nenhum contínuo', 'Nenhuma relatada', 'Apendicectomia (2015)', 'Praticante recreativa de corrida de rua.'),
(2, 2, 'Nenhuma conhecida', 'Losartana 50mg/dia', 'Hipertensão arterial controlada', 'Nenhum', 'Monitorar PA antes de exercícios de alta intensidade.'),
(3, 3, 'Nenhuma conhecida', 'Anticoncepcional oral', 'Escoliose torácica leve', 'Nenhum', 'Trabalha 8h/dia sentada (home office).'),
(4, 4, 'Anti-inflamatórios (AINEs)', 'Metformina 850mg', 'Diabetes Mellitus Tipo 2', 'Meniscectomia parcial joelho D (2018)', 'Encaminhado pelo serviço de ortopedia.');

-- 7. PLANOS DE TRATAMENTO / EPISÓDIOS CLÍNICOS (Alvo terapêutico de cada ciclo)
INSERT INTO fisio.plano_tratamento (
    plano_id, prontuario_id, profissional_id, modalidade_id,
    titulo, diagnostico_funcional, objetivos_terapeuticos, sessoes_previstas, dt_inicio, plano_situacao
) VALUES
(
    1, 1, 1, 1,
    'Lombociatalgia Mecânica à Direita',
    'Disfunção cinético-funcional lombar com irradiação ciática à direita e déficit de mobilidade neural.',
    'Reduzir quadro álgico para EVA < 2, restaurar flexibilidade de cadeia posterior e estabilizar core.',
    10, '2026-11-10', 'ATIVO'
),
(
    2, 2, 1, 1,
    'Capsulite Adesiva Ombro Direito',
    'Limitação severa de amplitude de movimento (ADM) ativo e passivo em flexão e rotação externa do ombro D.',
    'Ganhar ADM funcional acima de 160° de flexão e fortalecer manguito rotador sem dor.',
    12, '2026-11-01', 'ATIVO'
),
(
    3, 3, 2, 2,
    'Condicionamento Postural e Core (Pilates)',
    'Fraqueza de musculatura estabilizadora profunda (transverso e multífidos) associada a hipercifose postural.',
    'Promover controle motor pélvico, mobilidade torácica e resistência muscular postural.',
    12, '2026-11-09', 'ATIVO'
),
(
    4, 4, 3, 4,
    'Investigação Dor Medial Joelho Esquerdo',
    'Em avaliação clínica e análise de imagem (RM) para definição de conduta conservadora ou infiltração.',
    'Definir diagnóstico estrutural e plano de controle álgico articular.',
    1, '2026-11-13', 'ATIVO'
);

-- 8. SESSÕES (AGENDA + EVOLUÇÃO DIÁRIA VINCULADA AO PLANO)
INSERT INTO fisio.sessao (
    sessao_id, cliente_id, profissional_id, modalidade_id, plano_id,
    dt_hora_inicio, dt_hora_fim, sessao_tipo, pagamento_origem, sessao_situacao,
    observacoes_recepcao, registro_relato, registro_avaliacao, registro_conduta, registro_orientacoes,
    registro_dt_inicio, registro_dt_fim
) VALUES
-- Sessão 1: Avaliação Particular da Mariana (Plano 1)
(
    1, 1, 1, 1, 1,
    '2026-11-10 08:00:00', '2026-11-10 08:50:00', 'AVALIACAO', 'PARTICULAR', 'REALIZADA',
    'Primeira vez na clínica, encaminhada pelo ortopedista.',
    'Relata dor lombar irradiando para glúteo direito há 3 semanas, pior ao ficar sentada (EVA 7/10).',
    'Encurtamento severo de isquiotibiais, teste de Lasègue positivo a 45° à direita, força preservada.',
    'Realizada analgesia inicial com eletroterapia e soltura miofascial em região lombar e piriforme.',
    'Evitar corrida e impacto nesta semana; aplicar compressa morna lombar 20 min à noite.',
    '2026-11-10 08:05:00', '2026-11-10 08:52:00'
),
-- Sessão 2: Tratamento Convênio Unimed do João Pedro (Plano 2)
(
    2, 2, 1, 1, 2,
    '2026-11-10 09:00:00', '2026-11-10 09:50:00', 'TRATAMENTO', 'CONVENIO', 'REALIZADA',
    'Guia Unimed autorizada nº 884920.',
    'Refere melhora de 40% na rigidez matinal do ombro direito hoje (EVA 4/10). PA inicial: 120x80 mmHg.',
    NULL, -- Testes completos já registrados na avaliação do Plano 2
    'Mobilização articular grau II, exercícios pendulares e fortalecimento isométrico de manguito.',
    'Manter exercícios pendulares domiciliares 2x ao dia.',
    '2026-11-10 09:00:00', '2026-11-10 09:48:00'
),
-- Sessão 3: Pacote de Pilates Particular da Beatriz (Plano 3 - Realizada)
(
    3, 3, 2, 2, 3,
    '2026-11-11 10:00:00', '2026-11-11 10:50:00', 'TRATAMENTO', 'PARTICULAR', 'REALIZADA',
    'Pacote mensal fechado na recepção.',
    'Sem queixas álgicas hoje, boa disposição.',
    NULL,
    'Série de estabilidade de core no Reformer e extensão/mobilidade torácica no Cadillac.',
    'Manter atenção à ergonomia da cadeira durante o trabalho.',
    '2026-11-11 10:02:00', '2026-11-11 10:50:00'
),
-- Sessão 4: Pacote de Pilates Particular da Beatriz (Plano 3 - Agendada)
(
    4, 3, 2, 2, 3,
    '2026-11-13 10:00:00', '2026-11-13 10:50:00', 'TRATAMENTO', 'PARTICULAR', 'AGENDADA',
    '3ª sessão do pacote mensal.',
    NULL, NULL, NULL, NULL,
    NULL, NULL
),
-- Sessão 5: Pacote de Pilates Particular da Beatriz (Plano 3 - Faltou)
(
    5, 3, 2, 2, 3,
    '2026-11-09 10:00:00', '2026-11-09 10:50:00', 'TRATAMENTO', 'PARTICULAR', 'FALTOU',
    'Paciente avisou em cima da hora; regra do contrato desconta do pacote.',
    NULL, NULL, NULL, NULL,
    NULL, NULL
),
-- Sessão 6: Consulta Médica em Andamento do Carlos Eduardo (Plano 4)
(
    6, 4, 3, 4, 4,
    '2026-11-13 14:00:00', '2026-11-13 14:30:00', 'AVALIACAO', 'CONVENIO', 'EM_ANDAMENTO',
    'Trouxe ressonância magnética do joelho esquerdo.',
    'Dor medial no joelho esquerdo ao subir e descer escadas há 2 meses (EVA 6/10).',
    NULL, NULL, NULL,
    '2026-11-13 14:03:00', NULL
),
-- Sessão 7: 2ª Sessão da Mariana (Tratamento subsequente ao Plano 1)
(
    7, 1, 1, 1, 1,
    '2026-11-12 08:00:00', '2026-11-12 08:50:00', 'TRATAMENTO', 'PARTICULAR', 'AGENDADA',
    'Retorno pós-avaliação para início do protocolo.',
    NULL, NULL, NULL, NULL,
    NULL, NULL
);

-- 9. ROTEIRO / PROCEDIMENTOS APLICADOS NAS SESSÕES
INSERT INTO fisio.sessao_procedimento (sessao_id, procedimento_id, observacao) VALUES
(1, 1, 'TENS convencional 20 min em região lombar L4-S1'),
(1, 3, 'Liberação de piriforme e quadrado lombar direito'),
(2, 4, 'Exercícios isométricos e rotação externa com theraband leve'),
(3, 5, 'Footwork e Elephant - 2 molas vermelhas, 3x10'),
(3, 6, 'Roll back e Swan - mola azul, 3x8');

-- 10. FATURAMENTO
INSERT INTO fisio.faturamento (
    faturamento_id, cliente_id, pagamento_origem, convenio_id,
    valor_bruto, valor_desconto, valor_liquido, data_emissao, faturamento_situacao, observacoes
) VALUES
(1, 1, 'PARTICULAR', NULL, 150.00, 0.00,  150.00, '2026-11-10 08:55:00', 'CONSOLIDADO', 'Pagamento avulso na saída da avaliação.'),
(2, 3, 'PARTICULAR', NULL, 330.00, 30.00, 300.00, '2026-11-09 09:30:00', 'CONSOLIDADO', 'Pacote promocional 3 aulas de Pilates (R$ 100/aula).'),
(3, 2, 'CONVENIO',   1,    150.00, 0.00,  150.00, '2026-11-10 18:00:00', 'CONSOLIDADO', 'Lote TISS nº 202611-01 - Unimed.');

-- 11. ITENS DO FATURAMENTO
INSERT INTO fisio.faturamento_item (faturamento_item_id, faturamento_id, sessao_id, valor_item) VALUES
(1, 1, 1, 150.00),
(2, 2, 3, 100.00),
(3, 2, 4, 100.00),
(4, 2, 5, 100.00),
(5, 3, 2, 150.00);

-- 12. PARCELAS DE RECEBIMENTO
INSERT INTO fisio.recebimento_parcela (
    parcela_id, faturamento_id, numero_parcela, valor_parcela, data_vencimento,
    parcela_situacao, data_pagamento, pagamento_meio
) VALUES
(1, 1, 1, 150.00, '2026-11-10', 'PAGO',     '2026-11-10 08:56:00', 'PIX'),
(2, 2, 1, 150.00, '2026-11-09', 'PAGO',     '2026-11-09 09:32:00', 'CARTAO_CREDITO'),
(3, 2, 2, 150.00, '2026-12-09', 'PENDENTE', NULL,                  'CARTAO_CREDITO'),
(4, 3, 1, 150.00, '2026-12-10', 'PENDENTE', NULL,                  'FATURA_CONVENIO');

-- 13. IDENTIDADES EXATAS (H2 / Dev)
ALTER TABLE fisio.convenio            ALTER COLUMN convenio_id         RESTART WITH (SELECT COALESCE(MAX(convenio_id),         0)+1 FROM fisio.convenio);
ALTER TABLE fisio.profissional        ALTER COLUMN profissional_id     RESTART WITH (SELECT COALESCE(MAX(profissional_id),     0)+1 FROM fisio.profissional);
ALTER TABLE fisio.cliente             ALTER COLUMN cliente_id          RESTART WITH (SELECT COALESCE(MAX(cliente_id),          0)+1 FROM fisio.cliente);
ALTER TABLE fisio.prontuario          ALTER COLUMN prontuario_id       RESTART WITH (SELECT COALESCE(MAX(prontuario_id),       0)+1 FROM fisio.prontuario);
ALTER TABLE fisio.plano_tratamento    ALTER COLUMN plano_id            RESTART WITH (SELECT COALESCE(MAX(plano_id),            0)+1 FROM fisio.plano_tratamento);
ALTER TABLE fisio.sessao              ALTER COLUMN sessao_id           RESTART WITH (SELECT COALESCE(MAX(sessao_id),           0)+1 FROM fisio.sessao);
ALTER TABLE fisio.faturamento         ALTER COLUMN faturamento_id      RESTART WITH (SELECT COALESCE(MAX(faturamento_id),      0)+1 FROM fisio.faturamento);
ALTER TABLE fisio.faturamento_item    ALTER COLUMN faturamento_item_id RESTART WITH (SELECT COALESCE(MAX(faturamento_item_id), 0)+1 FROM fisio.faturamento_item);
ALTER TABLE fisio.recebimento_parcela ALTER COLUMN parcela_id          RESTART WITH (SELECT COALESCE(MAX(parcela_id),          0)+1 FROM fisio.recebimento_parcela);