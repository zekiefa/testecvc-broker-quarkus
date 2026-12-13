---
name: issue-tracker
description: Use when deciding whether a piece of work should be tracked, who may close or reopen it, and how a session ends in this repository. Covers the task-tracking policy (what counts as done, git/sync authority) for the broker repo. For the commands themselves, use the beads-task-system skill.
---

# Issue Tracker — política deste repositório

Esta skill diz **quando** e **com que autoridade** usar o rastreador de tarefas. Os
**comandos** (`bd ready`, `bd create`, `bd claim`, `bd close`) ficam na skill
**`beads-task-system`** — consulte-a para executar.

Este repositório usa **Beads** (`bd`) como fonte durável do trabalho. Listas locais, arquivos
de rascunho e memórias pessoais são úteis durante a sessão, mas **não** substituem o tracker.

## Quando registrar uma tarefa

Registre no tracker quando:

- a entrega vai atravessar mais de uma sessão ou mais de um agente;
- existe dependência/ordem entre itens (B só começa quando A fecha);
- o trabalho precisa sobreviver a um handoff;
- é um bug ou lacuna descoberta durante outra tarefa (ex.: um consumidor do broker que quebra
  com uma mudança de contrato).

**Não** registre: correção de uma linha que você já está fazendo, ajuste de formatação,
ou qualquer coisa concluída dentro da própria tarefa corrente.

## Regras de estado

- **Uma tarefa, um dono.** Claim antes de começar; solte se abandonar.
- **Fechar exige conclusão real**, não "fiz o código": a entrega precisa estar validada e
  mergeada (pipeline verde). Enquanto houver check pendente ou vermelho, a tarefa continua aberta.
- **Bloqueio não é dificuldade.** Marcar como bloqueada só quando uma condição externa impede o
  avanço (credencial ausente, dependência externa parada) e isso já se repetiu entre sessões.
- **Descrição é contrato.** Título curto e imperativo; descrição com o critério de aceite e o
  contexto de decisão (link para ADR/PRD quando existir). Quem pega a tarefa depois não deve
  precisar perguntar o que era.
- **Comentário em vez de reescrita.** Ao descobrir algo durante o trabalho, adicione um
  comentário (ex.: referência ao contrato ou ao PR); não reescreva o histórico.

## Cuidado específico deste repo: contrato e estoque

Duas classes de mudança exigem tarefa própria mesmo que pareçam pequenas:

- **Contrato público** (v1 catálogo, v2 alocação): mudar campo, status ou semântica **quebra
  consumidores**. Registre, descreva o impacto no serviço de reservas e atualize o YAML em
  `openapi/`.
- **Estoque/alocação** (hold, confirm, expiração): uma mudança de comportamento aqui pode
  gerar overbooking silencioso. Registre com o cenário de teste que reproduz.

## Autoridade sobre git e sincronização

| Ação | Padrão |
|---|---|
| Commit, push, merge | **só com pedido explícito** do usuário na sessão |
| Sync do tracker (`bd dolt push/pull`) | **só com pedido explícito** |
| Fechar/abrir tarefa | permitido durante o trabalho, seguindo as regras acima |
| Criar tarefa para trabalho futuro | permitido, e recomendado no fim da sessão |

Instrução explícita do usuário na conversa sempre prevalece sobre esta tabela — inclusive para
proibir o que aqui aparece permitido.

## Encerramento de sessão

1. **Registre o que sobrou** como tarefa (nada de TODO em markdown ou em memória).
2. **Rode os gates de qualidade** se houve mudança de código: `mvn verify` (cobertura) e, se
   tocou preço/estoque, a mutação (`-Pmutation`). Não declare pronto com teste vermelho.
3. **Atualize os estados**: feche o que terminou de fato, mantenha aberto o que está em voo.
4. **Reporte** arquivos alterados, validação executada, estado das tarefas e o próximo comando
   sugerido — sem executar git/sync por conta própria.

## Fora do escopo desta skill

- Sintaxe de comandos, `bd prime`, workflows de status e dependências → **`beads-task-system`**.
- Como buildar, testar e as convenções de código → **`AGENTS.md`**.
