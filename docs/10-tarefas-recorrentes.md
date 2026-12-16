# 10 — Tarefas recorrentes

## 1. Visão geral

O módulo de tarefas recorrentes permite criar tarefas que se repetem automaticamente conforme uma configuração definida pelo usuário.

Uma recorrência é representada por uma série (`RecurrenceSeries`), responsável por armazenar as regras de repetição e controlar a geração de novas ocorrências.

Cada ocorrência gerada é uma entidade `Task` independente, vinculada à série por meio de `recurrenceSeries` e `recurrenceSequence`.

O módulo oferece:

- Recorrências diárias, semanais e mensais.
- Intervalos personalizados de repetição.
- Seleção de dias da semana para recorrências semanais.
- Encerramento por quantidade de ocorrências ou data final.
- Geração automática da próxima ocorrência após a conclusão da tarefa atual.
- Atualização de uma ocorrência individual ou da ocorrência atual e das futuras.
- Cancelamento de uma ocorrência, das futuras ou da série inteira.
- Histórico de alterações na configuração da série.
- Integração com os lembretes de tarefas.

## 2. Estrutura da implementação

As principais classes envolvidas são:

| Camada | Classe | Responsabilidade |
|---|---|---|
| Service | `RecurrenceService` | Gerencia as séries e suas ocorrências |
| Component | `RecurrenceDateCalculator` | Calcula as próximas datas |
| Entity | `RecurrenceSeries` | Armazena a configuração da recorrência |
| Entity | `Task` | Representa cada ocorrência |
| Entity | `RecurrenceSeriesHistory` | Armazena alterações da configuração |
| Repository | `RecurrenceSeriesRepository` | Persiste e consulta séries |
| Repository | `RecurrenceSeriesHistoryRepository` | Persiste o histórico |
| Repository | `TaskRepository` | Consulta e persiste ocorrências |
| Service | `TaskReminderService` | Gerencia lembretes herdados da série |

Também participam da funcionalidade os DTOs de criação, atualização e cancelamento, além dos validadores e enums específicos de recorrência.

## 3. Modelo de dados

O módulo utiliza duas estruturas principais: `recurrence_series` e `tasks`.

### 3.1. RecurrenceSeries

A entidade `RecurrenceSeries` representa a configuração de uma recorrência.

Seus principais atributos são:

| Campo | Tipo | Descrição |
|---|---|---|
| id | Long | Identificador da série |
| project | Project | Projeto ao qual pertence |
| createdBy | User | Usuário que criou a série |
| frequency | RecurrenceFrequency | Frequência |
| intervalValue | Integer | Intervalo entre repetições |
| startDate | LocalDate | Data inicial |
| startTime | LocalTime | Horário inicial configurado |
| timezone | String | Fuso horário |
| endType | RecurrenceEndType | Tipo de encerramento |
| endDate | LocalDate | Data final, quando aplicável |
| maxOccurrences | Integer | Limite de ocorrências |
| occurrencesCreated | Integer | Quantidade de ocorrências criadas |
| status | RecurrenceSeriesStatus | Estado da série |
| weekDays | Set | Dias selecionados para recorrência semanal |
| reminderTypes | Set | Tipos de lembrete configurados |
| createdAt | LocalDateTime | Data de criação |
| updatedAt | LocalDateTime | Data da última atualização |

O contador `occurrencesCreated` começa em `1`, pois a primeira ocorrência é a própria tarefa utilizada para criar a série.

### 3.2. Relação com Task

Cada ocorrência é armazenada na tabela `tasks`.

A entidade possui:

- `recurrenceSeries`: referência à série.
- `recurrenceSequence`: número sequencial da ocorrência.
- `nextOccurrenceGenerated`: indicador de que a próxima ocorrência já foi processada.

Exemplo:

| Tarefa | recurrenceSequence |
|---|---:|
| Reunião semanal — primeira ocorrência | 1 |
| Reunião semanal — segunda ocorrência | 2 |
| Reunião semanal — terceira ocorrência | 3 |
| Reunião semanal — quarta ocorrência | 4 |

Essa estrutura permite identificar a posição de cada tarefa dentro da série.

### 3.3. Histórico da série

A entidade `RecurrenceSeriesHistory` registra alterações na configuração da recorrência.

São armazenados:

- Série relacionada.
- Projeto.
- Usuário responsável pela alteração.
- Nome do campo alterado.
- Valor anterior.
- Novo valor.
- Data da alteração.

O histórico é diferente do `TaskHistory`: o primeiro acompanha mudanças na configuração da série; o segundo acompanha mudanças nas tarefas individuais.

## 4. Frequências disponíveis

O enum `RecurrenceFrequency` define três frequências:

```java
public enum RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY
}
```

### 4.1. DAILY

Recorrência diária.

O campo `intervalValue` determina a quantidade de dias entre ocorrências.

Exemplos:

| Intervalo | Repetição |
|---|---|
| 1 | Todos os dias |
| 2 | A cada 2 dias |
| 3 | A cada 3 dias |
| 7 | A cada 7 dias |

O cálculo utiliza:

`currentDate.plusDays(intervalValue)`

### 4.2. WEEKLY

Recorrência semanal.

Permite selecionar os dias da semana nos quais a tarefa deve ocorrer.

Exemplo:

```json
{
  "frequency": "WEEKLY",
  "intervalValue": 1,
  "weekDays": [
    "MONDAY",
    "WEDNESDAY",
    "FRIDAY"
  ]
}
```

Os dias disponíveis são:

- MONDAY
- TUESDAY
- WEDNESDAY
- THURSDAY
- FRIDAY
- SATURDAY
- SUNDAY

O intervalo determina a quantidade de semanas entre os ciclos.

O cálculo considera a semana da data inicial como referência e procura a próxima data válida, respeitando os dias selecionados e o intervalo configurado.

### 4.3. MONTHLY

Recorrência mensal.

O intervalo determina quantos meses devem passar entre ocorrências.

Exemplos:

| Intervalo | Repetição |
|---|---|
| 1 | Todo mês |
| 2 | A cada 2 meses |
| 3 | A cada 3 meses |
| 12 | Uma vez por ano |

O cálculo utiliza o dia do mês da data inicial como referência.

Quando determinado mês não possui esse dia, é utilizado o último dia daquele mês.

Exemplo:

Uma recorrência iniciada em 31 de janeiro poderá gerar sua próxima ocorrência em 28 ou 29 de fevereiro, dependendo do ano.

## 5. Configuração de encerramento

O enum `RecurrenceEndType` define três possibilidades:

```java
public enum RecurrenceEndType {
    NEVER,
    AFTER_OCCURRENCES,
    ON_DATE
}
```

### 5.1. NEVER

A série não possui limite de ocorrências nem data final.

Nesse caso:

- `endDate` deve ser nulo.
- `maxOccurrences` deve ser nulo.

A série continua ativa até ser cancelada ou encerrada por outra regra de negócio.

### 5.2. AFTER_OCCURRENCES

A série termina após atingir uma quantidade máxima de ocorrências.

Exemplo:

```json
{
  "endType": "AFTER_OCCURRENCES",
  "maxOccurrences": 10
}
```

A quantidade inclui a ocorrência inicial.

Se o limite for 10, a série poderá possuir até 10 tarefas.

### 5.3. ON_DATE

A série termina em uma data específica.

Exemplo:

```json
{
  "endType": "ON_DATE",
  "endDate": "2027-01-31"
}
```

Uma nova ocorrência só será gerada se sua data calculada não ultrapassar a data final.

A própria data final pode ser utilizada como data de uma ocorrência.

## 6. Criação de uma recorrência

A recorrência é configurada durante a criação de uma tarefa.

Endpoint:

`POST /api/projects/{projectId}/tasks`

A configuração é enviada no campo `recurrence` do `TaskRequest`.

Exemplo:

```json
{
  "title": "Revisar relatórios",
  "description": "Revisão periódica dos relatórios do projeto",
  "priority": "HIGH",
  "dueDate": "2026-12-20",
  "dueTime": "09:00",
  "recurrence": {
    "frequency": "WEEKLY",
    "intervalValue": 1,
    "startDate": "2026-12-20",
    "startTime": "09:00",
    "timezone": "America/Sao_Paulo",
    "endType": "AFTER_OCCURRENCES",
    "endDate": null,
    "maxOccurrences": 8,
    "weekDays": [
      "MONDAY"
    ]
  }
}
```

### 6.1. Regras de criação

A implementação exige:

- Frequência obrigatória.
- Intervalo positivo.
- Data inicial obrigatória.
- Fuso horário válido.
- Tipo de encerramento obrigatório.
- Configuração de encerramento compatível com o tipo selecionado.
- Pelo menos um dia da semana para recorrências semanais.
- Nenhum dia da semana para recorrências diárias ou mensais.
- Data final igual ou posterior à data inicial, quando utilizado `ON_DATE`.
- Quantidade máxima positiva, quando utilizado `AFTER_OCCURRENCES`.

Além disso, a criação da tarefa recorrente possui regras específicas:

- A tarefa precisa possuir data de vencimento.
- A data de vencimento inicial deve ser igual à data inicial da recorrência.
- O status inicial não pode ser `DONE` ou `CANCELED`.
- A recorrência recebe o fuso horário configurado em sua série.

A série é criada com status `ACTIVE` e contador inicial igual a `1`.

## 7. Geração automática de ocorrências

A geração da próxima ocorrência é realizada pelo método:

`RecurrenceService.generateNextOccurrence()`

Esse método é chamado pelo fluxo de conclusão de tarefas recorrentes.

### 7.1. Fluxo de geração

O processo executa as seguintes etapas:

1. Verifica se a tarefa atual existe.
2. Verifica se o usuário responsável pela conclusão foi informado.
3. Confirma que a tarefa pertence a uma série recorrente.
4. Obtém um bloqueio pessimista da série.
5. Atualiza o estado da tarefa atual no contexto de persistência.
6. Verifica se a tarefa está concluída.
7. Valida o número sequencial da ocorrência.
8. Verifica se a próxima ocorrência já foi gerada.
9. Verifica se já existe uma tarefa com a próxima sequência.
10. Confirma que a série continua ativa.
11. Calcula a próxima data.
12. Verifica se a nova ocorrência respeita o encerramento configurado.
13. Cria a nova tarefa.
14. Copia as informações necessárias da ocorrência atual.
15. Incrementa o contador da série.
16. Encerra a série caso o limite de ocorrências tenha sido atingido.
17. Associa a nova tarefa à série e à sequência correspondente.
18. Salva a nova tarefa.
19. Herda os lembretes configurados na série.
20. Registra a criação no histórico.
21. Marca a ocorrência atual como processada.

### 7.2. Dados herdados

A nova ocorrência recebe:

- Título.
- Descrição.
- Projeto.
- Criador original da série.
- Responsável atual.
- Prioridade.
- Horário de vencimento.
- Fuso horário da série.
- Categorias.
- Identificação da série.
- Número sequencial.

O status inicial da nova ocorrência utiliza o padrão da entidade `Task`: `TODO`.

A data de vencimento é calculada pelo `RecurrenceDateCalculator`.

### 7.3. Proteção contra duplicidade

A implementação utiliza duas estratégias importantes:

**Bloqueio pessimista**

O método `findByIdForUpdate()` utiliza `PESSIMISTIC_WRITE` para bloquear a série durante o processamento.

**Controle sequencial**

Antes de criar uma nova tarefa, o serviço verifica se já existe uma ocorrência com a sequência seguinte.

O campo `nextOccurrenceGenerated` também indica se o processamento já foi realizado.

Essas verificações ajudam a evitar a criação duplicada de ocorrências em situações de concorrência ou repetição do processamento.

### 7.4. Encerramento automático

A série pode ser encerrada automaticamente quando:

- O limite de ocorrências foi atingido.
- A próxima data calculada ultrapassa a data final.

O status passa para `ENDED`.

Uma série encerrada não gera novas ocorrências.

## 8. Atualização de recorrências

Endpoint:

`PATCH /api/tasks/{id}/recurrence`

A atualização utiliza o DTO `RecurrenceUpdateRequest`.

O campo `scope` determina quais tarefas serão afetadas.

Existem duas opções:

```java
public enum RecurrenceUpdateScope {
    THIS_OCCURRENCE,
    THIS_AND_FUTURE
}
```

### 8.1. THIS_OCCURRENCE

Atualiza somente a ocorrência indicada.

Permite alterar:

- Título.
- Descrição.
- Prioridade.
- Data de vencimento.
- Horário de vencimento.
- Responsável.
- Categorias.

Não permite alterar a configuração da série.

Isso significa que a frequência, o intervalo, a data inicial, o fuso horário e as regras de encerramento permanecem inalterados.

### 8.2. THIS_AND_FUTURE

Atualiza a ocorrência atual e as ocorrências futuras pendentes.

Além dos campos da tarefa, permite modificar a configuração da série:

- Frequência.
- Intervalo.
- Data inicial.
- Horário inicial.
- Fuso horário.
- Tipo de encerramento.
- Data final.
- Quantidade máxima de ocorrências.
- Dias da semana.

O processo:

1. Atualiza a configuração da série.
2. Registra as alterações no histórico da série.
3. Recalcula as datas das ocorrências pendentes a partir da sequência atual.
4. Atualiza os dados das ocorrências pendentes.
5. Atualiza as categorias, quando solicitado.
6. Reagenda os lembretes pendentes.

As ocorrências anteriores à sequência atual não são recalculadas.

### 8.3. Tratamento de campos ausentes

O DTO utiliza `JsonNullable<T>` para distinguir três situações:

- Campo não enviado: mantém o valor atual.
- Campo enviado com valor: atualiza o valor.
- Campo enviado explicitamente como `null`: pode representar remoção, quando permitido.

Entretanto, alguns campos não aceitam `null`, como prioridade, data de vencimento e responsável.

Para remover todas as categorias, por exemplo, deve ser enviada uma coleção vazia:

```json
{
  "scope": "THIS_OCCURRENCE",
  "categoryIds": []
}
```

### 8.4. Restrições de atualização

A atualização só é permitida quando:

- A tarefa pertence a uma série recorrente.
- A série está ativa.
- A ocorrência não está concluída.
- A ocorrência não está cancelada.
- O escopo foi informado.

O método `updateOccurrence()` utiliza `Propagation.REQUIRES_NEW`, executando a operação em uma nova transação.

## 9. Cancelamento de recorrências

O cancelamento utiliza o endpoint:

`PATCH /api/tasks/{id}/cancel?scope={scope}`

O parâmetro `scope` determina o alcance da operação.

O enum utilizado é:

```java
public enum RecurrenceCancellationScope {
    THIS_OCCURRENCE,
    THIS_AND_FUTURE,
    ENTIRE_SERIES
}
```

### 9.1. THIS_OCCURRENCE

Cancela somente a ocorrência atual.

Comportamento:

- A tarefa atual passa para `CANCELED`.
- Seus lembretes pendentes são cancelados.
- O histórico registra a ação `CANCELED`.
- A série permanece ativa.

As demais ocorrências não são canceladas.

### 9.2. THIS_AND_FUTURE

Cancela a ocorrência atual e todas as ocorrências futuras pendentes.

Comportamento:

- A ocorrência atual é cancelada.
- A série passa para `ENDED`.
- As ocorrências futuras pendentes são canceladas.
- Os lembretes pendentes dessas tarefas também são cancelados.
- Cada tarefa afetada recebe um registro de histórico.

As ocorrências anteriores à atual não são alteradas.

### 9.3. ENTIRE_SERIES

Cancela a série inteira.

Comportamento:

- A ocorrência atual é cancelada.
- A série passa para `CANCELED`.
- Todas as demais ocorrências pendentes são canceladas.
- Os lembretes pendentes são cancelados.
- O histórico de cada ocorrência cancelada é registrado.

### 9.4. Resumo dos escopos

| Escopo | Ocorrência atual | Futuras pendentes | Status da série |
|---|---|---|---|
| THIS_OCCURRENCE | Cancelada | Mantidas | ACTIVE |
| THIS_AND_FUTURE | Cancelada | Canceladas | ENDED |
| ENTIRE_SERIES | Cancelada | Canceladas | CANCELED |

Ocorrências já concluídas não são canceladas pelo processamento das ocorrências pendentes.

O serviço também impede o cancelamento de uma ocorrência que já esteja concluída ou cancelada.

## 10. Integração com lembretes

As séries recorrentes possuem uma configuração própria de tipos de lembrete.

Esses valores são armazenados em `recurrence_series_reminder_types`.

Quando uma nova ocorrência é gerada, o método:

`TaskReminderService.inheritSeriesReminders()`

consulta os tipos configurados na série e cria os lembretes correspondentes para a nova tarefa.

A configuração pode incluir:

- AT_DUE_TIME
- FIFTEEN_MINUTES
- THIRTY_MINUTES
- ONE_HOUR
- TWO_HOURS
- ONE_DAY
- TWO_DAYS
- ONE_WEEK

### 10.1. Atualização dos lembretes

Quando uma ocorrência é atualizada, os lembretes pendentes podem ser:

- Reagendados após alteração da data ou horário.
- Atualizados quando o responsável é alterado.
- Cancelados quando a tarefa deixa de possuir data de vencimento.

Quando a configuração de lembretes de uma ocorrência recorrente é alterada pelo serviço de lembretes, a série também recebe a nova configuração.

Essa configuração é sincronizada com as ocorrências pendentes a partir da ocorrência selecionada.

### 10.2. Cálculo do horário

O horário padrão utilizado quando a tarefa não possui `dueTime` é `09:00`.

O cálculo considera:

- Data de vencimento.
- Horário de vencimento.
- Fuso horário da série, quando recorrente.

Os lembretes são convertidos para `Instant` antes de serem persistidos.

## 11. Histórico

Existem dois níveis de histórico.

### 11.1. Histórico das ocorrências

Utiliza a tabela `task_history`.

Registra a criação das ocorrências e as alterações realizadas em cada tarefa.

Entre os campos acompanhados estão:

- Título.
- Descrição.
- Prioridade.
- Data de vencimento.
- Horário de vencimento.
- Responsável.
- Categorias.

### 11.2. Histórico da série

Utiliza a tabela `recurrence_series_history`.

Registra alterações na configuração geral da recorrência.

Entre os campos registrados estão:

- frequency
- intervalValue
- startDate
- startTime
- timezone
- endType
- endDate
- maxOccurrences
- weekDays

Cada registro armazena o valor anterior, o novo valor e o usuário responsável pela alteração.

## 12. Validações

O módulo possui validadores específicos para garantir a consistência das configurações.

### 12.1. Criação

O `RecurrenceRequestValidator` verifica:

- Compatibilidade entre tipo de encerramento e seus campos.
- Compatibilidade entre frequência e dias da semana.

O `RecurrenceStartDateValidator` verifica se a data inicial não está no passado.

O `TimezoneValidator` verifica se o fuso horário informado é reconhecido por `ZoneId`.

A própria entidade `RecurrenceSeries` também valida:

- Campos obrigatórios.
- Intervalo positivo.
- Fuso horário válido.
- Data inicial.
- Configuração de encerramento.
- Dias da semana.

### 12.2. Atualização

O `RecurrenceUpdateRequestValidator` verifica:

- Campos da tarefa.
- Campos de configuração da série.
- Compatibilidade entre escopo e campos enviados.
- Frequência e dias da semana.
- Configuração de encerramento.
- Validade do fuso horário.
- Datas inicial e final.

A entidade também valida a configuração consolidada depois da aplicação dos valores novos e dos valores mantidos.

## 13. Concorrência e transações

A recorrência possui mecanismos específicos para proteger operações simultâneas.

O repositório `RecurrenceSeriesRepository` disponibiliza:

`findByIdForUpdate()`

Esse método utiliza bloqueio pessimista de escrita.

O bloqueio é utilizado nos processos de:

- Geração de ocorrências.
- Atualização de séries.
- Cancelamento de ocorrências.

A geração também utiliza controle sequencial e o campo `nextOccurrenceGenerated`.

Esses mecanismos são importantes porque duas operações simultâneas não devem gerar a mesma próxima ocorrência ou modificar a série de maneira inconsistente.

## 14. Limitações e pontos de atenção

Alguns detalhes merecem atenção na evolução do módulo:

1. **Horário inicial:** embora `startTime` exista na configuração da série, a geração da próxima tarefa copia `dueTime` da ocorrência atual. Portanto, o cálculo efetivo do horário da nova ocorrência não utiliza diretamente `series.startTime`.

2. **Validação de data:** o validador `RecurrenceStartDateValidator` utiliza `LocalDate.now()` do ambiente, enquanto a entidade `RecurrenceSeries` compara a data usando o fuso horário configurado. Isso pode produzir diferenças próximas à mudança de dia.

3. **Atualização de ocorrências:** somente ocorrências retornadas pela consulta de ocorrências pendentes são atualizadas. Ocorrências concluídas ou canceladas não fazem parte desse processamento.

4. **Histórico:** o histórico da série registra alterações de configuração, mas não substitui o histórico individual de cada tarefa.

5. **Exclusão:** o relacionamento entre histórico e série precisa ser considerado ao excluir dados. Os registros de `recurrence_series_history` possuem referências obrigatórias à série, ao projeto e ao usuário.

6. **Configuração semanal:** recorrências semanais exigem pelo menos um dia selecionado. Frequências diárias e mensais não aceitam dias da semana.

## 15. Resumo

O módulo de recorrência permite transformar uma tarefa comum em uma série de ocorrências geradas automaticamente.

A entidade `RecurrenceSeries` controla as regras de repetição, enquanto cada ocorrência é armazenada individualmente na tabela `tasks`.

A implementação oferece frequências diárias, semanais e mensais, encerramento por quantidade ou data, atualização por escopo e cancelamento seletivo.

A integração com lembretes permite que novas ocorrências herdem as configurações da série.

O uso de histórico, bloqueios pessimistas e controle sequencial contribui para manter a consistência das operações e evitar duplicações.