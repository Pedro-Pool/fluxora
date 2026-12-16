# 11. Lembretes e notificações

## 1. Visão geral

O Fluxora possui um sistema de lembretes associado às tarefas e um sistema de notificações para informar os usuários sobre eventos relacionados às suas atividades.

Os lembretes permitem configurar avisos antes ou no horário previsto para uma tarefa. Quando chega o momento programado, o sistema processa o lembrete e cria uma notificação para o usuário responsável pela tarefa.

O processamento é automático, realizado por um agendador do Spring.

O sistema contempla:

- Configuração de lembretes para tarefas.
- Diferentes intervalos de antecedência.
- Lembretes associados a tarefas recorrentes.
- Reagendamento quando a data ou horário da tarefa muda.
- Cancelamento de lembretes quando a tarefa é concluída, cancelada ou excluída.
- Processamento automático dos lembretes vencidos.
- Criação de notificações.
- Consulta, leitura e exclusão de notificações.

## 2. Arquitetura

As principais classes envolvidas são:

| Classe | Responsabilidade |
|---|---|
| `TaskReminder` | Entidade que representa um lembrete. |
| `TaskReminderService` | Configuração, consulta, sincronização e reagendamento de lembretes. |
| `TaskReminderProcessingService` | Processamento individual dos lembretes. |
| `TaskReminderScheduler` | Execução automática do processamento. |
| `Notification` | Entidade que representa uma notificação. |
| `NotificationService` | Consulta e gerenciamento das notificações. |
| `NotificationController` | Endpoints REST das notificações. |
| `TaskReminderRepository` | Persistência e consultas dos lembretes. |
| `NotificationRepository` | Persistência e consultas das notificações. |
| `TaskReminderTypeConverter` | Conversão dos tipos de lembrete para valores armazenados no banco. |

O fluxo principal é:

1. O serviço configura os lembretes de uma tarefa.
2. Os lembretes são persistidos com seus respectivos horários de envio.
3. O agendador consulta os lembretes pendentes cujo horário chegou.
4. O serviço de processamento verifica cada lembrete.
5. Uma notificação é criada para o usuário responsável.
6. O lembrete passa para o estado `SENT`.

## 3. Tipos de lembrete

Os tipos disponíveis estão definidos em `TaskReminderType`:

| Enum | Valor armazenado no banco | Momento do envio |
|---|---|---|
| `AT_DUE_TIME` | `AT_DUE_TIME` | No horário da tarefa |
| `FIFTEEN_MINUTES` | `15_MINUTES` | 15 minutos antes |
| `THIRTY_MINUTES` | `30_MINUTES` | 30 minutos antes |
| `ONE_HOUR` | `1_HOUR` | 1 hora antes |
| `TWO_HOURS` | `2_HOURS` | 2 horas antes |
| `ONE_DAY` | `1_DAY` | 1 dia antes |
| `TWO_DAYS` | `2_DAYS` | 2 dias antes |
| `ONE_WEEK` | `1_WEEK` | 1 semana antes |

Uma tarefa pode possuir até oito tipos de lembrete.

A conversão entre os nomes dos enums e os valores armazenados no banco é realizada por `TaskReminderTypeConverter`.

Essa conversão é necessária porque alguns valores persistidos são diferentes dos nomes utilizados no Java.

## 4. Estados dos lembretes

A classe `TaskReminderStatus` define três estados:

| Estado | Descrição |
|---|---|
| `PENDING` | Lembrete aguardando processamento. |
| `SENT` | Lembrete processado e notificação criada. |
| `CANCELED` | Lembrete cancelado e não deve ser enviado. |

As transições são controladas pelos métodos da entidade `TaskReminder`:

- `markAsSent()`: altera o estado para `SENT` e registra o horário de envio.
- `cancel()`: altera um lembrete pendente para `CANCELED`.
- `reschedule()`: altera o horário de envio de um lembrete pendente.
- `updatedRecipient()`: altera o usuário destinatário de um lembrete pendente.

Lembretes que já foram enviados ou cancelados não podem ser modificados por esses métodos.

## 5. Entidade TaskReminder

A entidade `TaskReminder` representa um lembrete associado a uma tarefa e a um usuário.

Tabela: `task_reminders`.

Principais atributos:

| Campo | Descrição |
|---|---|
| `id` | Identificador do lembrete. |
| `task` | Tarefa relacionada. |
| `user` | Usuário que receberá o lembrete. |
| `reminderType` | Tipo de lembrete. |
| `sendAt` | Instante programado para envio. |
| `status` | Estado atual do lembrete. |
| `createdAt` | Data de criação. |
| `sentAt` | Data efetiva do processamento. |

Os horários são representados utilizando `Instant`, permitindo armazenar instantes absolutos independentemente do fuso horário do usuário.

Ao criar um lembrete, seu estado inicial é `PENDING`.

O construtor exige que tarefa, usuário, tipo e horário de envio sejam informados.

## 6. Configuração dos lembretes

A lógica de configuração está implementada em `TaskReminderService`.

O método principal é:

`configure(taskId, request, email)`

Antes de configurar os lembretes, o serviço verifica:

1. Se o usuário autenticado existe.
2. Se a tarefa existe.
3. Se o usuário autenticado é o responsável atual pela tarefa.
4. Se os tipos de lembrete foram informados.
5. Se a tarefa está em estado `TODO` ou `IN_PROGRESS`.
6. Se a tarefa possui data de vencimento.

Somente o responsável atual pela tarefa pode configurar ou consultar seus lembretes.

Se a tarefa não possuir responsável ou pertencer a outro usuário, a operação é rejeitada.

### 6.1. Sincronização

O serviço compara os tipos solicitados com os lembretes já existentes.

O processo realiza as seguintes operações:

- Cancela lembretes pendentes cujos tipos foram removidos.
- Recalcula o horário dos lembretes que continuam configurados.
- Atualiza o destinatário dos lembretes pendentes.
- Cria novos lembretes para os tipos adicionados.
- Evita criar duplicatas de lembretes ativos do mesmo tipo.

Se o horário calculado de um lembrete estiver no passado ou já tiver chegado, ele será cancelado e seu tipo será incluído em `unavailableTypes`.

Isso impede que o sistema programe um lembrete para um horário que já passou.

### 6.2. Resposta da configuração

A resposta é representada por `TaskReminderConfigurationResponse`.

Ela contém:

- `reminders`: lista de lembretes não cancelados.
- `unavailableTypes`: tipos que não puderam ser programados porque seus horários já passaram.

Cada item da lista de lembretes é representado por `TaskReminderResponse`, que contém:

- `id`
- `reminderType`
- `sendAt`
- `status`
- `createdAt`
- `sentAt`

## 7. Cálculo do horário de envio

O método `calculateSendAt()` calcula o instante em que o lembrete deverá ser processado.

O cálculo considera:

1. Data de vencimento da tarefa.
2. Horário de vencimento da tarefa.
3. Fuso horário aplicável.
4. Antecedência definida pelo tipo de lembrete.

Se a tarefa não possuir `dueTime`, o sistema utiliza `09:00` como horário padrão.

O fuso horário é determinado da seguinte maneira:

- Para tarefas recorrentes, utiliza o fuso horário da série.
- Para tarefas não recorrentes, utiliza o fuso horário da própria tarefa.

Primeiro, o sistema combina a data e o horário de vencimento com o fuso horário para obter o instante absoluto.

Depois, subtrai a antecedência correspondente ao tipo de lembrete.

Exemplo:

Uma tarefa possui vencimento em 20/12/2026 às 10:00, no fuso horário de São Paulo.

Um lembrete `ONE_HOUR` será programado para uma hora antes do vencimento.

O lembrete `AT_DUE_TIME` será programado exatamente para o horário de vencimento.

## 8. Lembretes em tarefas recorrentes

O sistema integra os lembretes ao mecanismo de recorrências.

A entidade `RecurrenceSeries` armazena os tipos de lembrete configurados para uma série.

Quando uma nova ocorrência é gerada, o método `inheritSeriesReminders()` é chamado.

Esse método:

1. Verifica se a tarefa pertence a uma série recorrente.
2. Verifica se existe data de vencimento.
3. Recupera os tipos de lembrete configurados na série.
4. Cria os lembretes correspondentes para a nova ocorrência.

### 8.1. Configuração de uma série

Quando os lembretes são configurados em uma ocorrência recorrente, o serviço atualiza também os tipos armazenados na série.

A sincronização é aplicada às ocorrências pendentes a partir da ocorrência selecionada.

Isso permite manter os lembretes das próximas ocorrências alinhados com a configuração atual da série.

A atualização dos tipos de lembrete é permitida somente enquanto a série estiver ativa.

## 9. Reagendamento e cancelamento

O sistema mantém os lembretes sincronizados com as alterações realizadas nas tarefas.

### 9.1. Alteração de data ou horário

Quando a data ou o horário de vencimento de uma tarefa ativa é alterado, o método `reschedulePendingReminders()` recalcula os horários dos lembretes pendentes.

Se a tarefa perder sua data de vencimento, os lembretes pendentes são cancelados.

Se o novo horário calculado já tiver passado, o lembrete também será cancelado.

### 9.2. Alteração do responsável

Quando o responsável pela tarefa muda, os lembretes pendentes passam a ter o novo responsável como destinatário.

Essa atualização é realizada pelo método `updatePendingRecipients()`.

### 9.3. Conclusão e cancelamento

Quando uma tarefa passa para `DONE` ou `CANCELED`, seus lembretes pendentes são cancelados.

O mesmo comportamento é aplicado ao cancelar tarefas recorrentes e suas ocorrências futuras.

### 9.4. Exclusão

Antes da exclusão de uma tarefa, o `TaskService` cancela seus lembretes pendentes.

No fluxo de exclusão de uma tarefa com subtarefas, os lembretes pendentes das subtarefas também são cancelados.

## 10. Processamento automático

O processamento automático é implementado por `TaskReminderScheduler`.

A aplicação habilita o agendamento por meio da anotação:

`@EnableScheduling`

Essa anotação está presente em `FluxoraApplication`.

O método responsável pelo processamento é:

`processDueReminders()`

Ele utiliza a anotação:

`@Scheduled(cron = "${fluxora.reminders.scheduler-cron:0 * * * * *}")`

O valor padrão executa o processamento a cada minuto, no segundo zero.

A expressão pode ser sobrescrita pela propriedade `fluxora.reminders.scheduler-cron`.

### 10.1. Busca dos lembretes vencidos

O agendador consulta o repositório utilizando `findDueReminders()`.

São selecionados os lembretes que atendem às condições:

- Estado igual a `PENDING`.
- `sendAt` menor ou igual ao instante atual.

Os resultados são ordenados por:

1. `sendAt`, em ordem crescente.
2. `id`, em ordem crescente.

Cada lembrete é encaminhado individualmente para `TaskReminderProcessingService`.

Se ocorrer uma exceção durante o processamento de um lembrete, o erro é registrado no log e o agendador continua tentando processar os demais.

## 11. Processamento individual

A classe `TaskReminderProcessingService` é responsável por processar cada lembrete.

O método principal é:

`processReminder(reminderId)`

O processamento ocorre dentro de uma transação.

### 11.1. Bloqueio e validação

O serviço recupera o lembrete por meio de `findByIdForUpdate()`.

Esse método utiliza bloqueio pessimista de escrita (`PESSIMISTIC_WRITE`).

Em seguida, verifica:

- Se o lembrete existe.
- Se seu estado ainda é `PENDING`.
- Se seu horário de envio já chegou.

Se alguma dessas condições não for atendida, o processamento termina sem criar uma notificação.

### 11.2. Criação da notificação

Se o lembrete estiver apto ao processamento, o serviço verifica se já existe uma notificação associada àquele lembrete e usuário.

Essa verificação é realizada por:

`existsByReminderIdAndUserId()`

Se ainda não existir uma notificação, ela será criada com:

- Título: `Task reminder`
- Mensagem: `Your task "<task title>" is due`
- Identificador da tarefa.
- Usuário destinatário.
- Referência ao lembrete.

Após a criação da notificação, o lembrete é marcado como `SENT`.

### 11.3. Idempotência

O processamento possui mecanismos para evitar a criação duplicada de notificações.

São utilizados:

- Bloqueio pessimista do registro.
- Verificação do estado `PENDING`.
- Verificação da existência de notificação associada ao lembrete.

Dessa forma, um lembrete já processado não deve gerar uma nova notificação em uma execução posterior.

## 12. Entidade Notification

A entidade `Notification` representa uma notificação apresentada ao usuário.

Tabela: `notifications`.

Principais atributos:

| Campo | Descrição |
|---|---|
| `id` | Identificador da notificação. |
| `reminder` | Lembrete associado, quando existente. |
| `user` | Usuário destinatário. |
| `taskId` | Identificador da tarefa relacionada. |
| `title` | Título da notificação. |
| `message` | Conteúdo da notificação. |
| `createdAt` | Instante de criação. |
| `readAt` | Instante em que foi marcada como lida. |

O relacionamento com `TaskReminder` é opcional.

Isso permite que notificações sejam criadas por outros eventos do sistema, sem necessariamente estarem associadas a lembretes.

Um exemplo é a notificação de tarefa desbloqueada, criada pelo `NotificationService`.

O campo `taskId` é armazenado como um identificador numérico, não como relacionamento JPA com `Task`.

Por isso, a resposta da API inclui `taskAvailable`, que informa se a tarefa relacionada ainda existe.

## 13. Gerenciamento das notificações

A lógica de gerenciamento está implementada em `NotificationService`.

As operações disponíveis são:

### 13.1. Consultar notificações

`findAll(filter, pageable, email)`

Retorna as notificações do usuário autenticado, ordenadas por:

- Data de criação decrescente.
- Identificador decrescente.

O filtro pode ser:

| Filtro | Resultado |
|---|---|
| `ALL` | Todas as notificações. |
| `UNREAD` | Somente notificações não lidas. |
| `READ` | Somente notificações lidas. |

Quando nenhum filtro é informado, o comportamento padrão é `ALL`.

### 13.2. Marcar como lida

`markAsRead(id, email)`

Localiza a notificação pertencente ao usuário autenticado.

Se ela não pertencer ao usuário, retorna erro de recurso não encontrado.

O método `markAsRead()` da entidade registra `readAt` somente quando ainda não existe uma data de leitura.

Portanto, a operação é idempotente.

### 13.3. Marcar todas como lidas

`markAllAsRead(email)`

Marca todas as notificações não lidas do usuário como lidas.

Retorna a quantidade de registros atualizados.

### 13.4. Contar notificações não lidas

`countUnread(email)`

Retorna a quantidade de notificações não lidas do usuário autenticado.

### 13.5. Excluir uma notificação

`delete(id, email)`

Exclui uma notificação pertencente ao usuário autenticado.

Se ela não pertencer ao usuário, a operação retorna erro de recurso não encontrado.

### 13.6. Excluir todas as notificações

`deleteAll(email)`

Remove todas as notificações do usuário autenticado.

Retorna a quantidade de registros excluídos.

## 14. Endpoints REST de notificações

O controller responsável é `NotificationController`.

Prefixo:

`/api/notifications`

Todos os endpoints exigem autenticação.

| Método | Endpoint | Descrição | Resposta |
|---|---|---|---|
| GET | `/api/notifications` | Lista notificações com paginação e filtro. | 200 |
| PATCH | `/api/notifications/{id}/read` | Marca uma notificação como lida. | 200 |
| PATCH | `/api/notifications/read-all` | Marca todas como lidas. | 200 |
| GET | `/api/notifications/unread/count` | Consulta a quantidade de não lidas. | 200 |
| DELETE | `/api/notifications/{id}` | Exclui uma notificação. | 204 |
| DELETE | `/api/notifications` | Exclui todas as notificações do usuário. | 200 |

### 14.1. Parâmetros de consulta

Na listagem:

- `filter`: `ALL`, `UNREAD` ou `READ`.
- `page`: página solicitada, padrão `0`.
- `size`: quantidade de registros, padrão `10`.

A API rejeita páginas negativas e tamanhos menores que um.

### 14.2. Resposta de notificação

O DTO `NotificationResponse` contém:

- `id`
- `taskId`
- `title`
- `message`
- `createdAt`
- `readAt`
- `read`
- `taskAvailable`

O campo `read` indica se a notificação já foi lida.

O campo `taskAvailable` indica se a tarefa relacionada ainda existe.

## 15. Endpoints de configuração de lembretes

Existe uma distinção importante entre a implementação interna e a API REST.

O projeto possui:

- `TaskReminderService.configure()`
- `TaskReminderService.findByTask()`

Entretanto, nos controllers analisados, não foi identificado nenhum endpoint que exponha diretamente essas operações.

O `TaskController` não possui rotas específicas para configurar ou consultar lembretes, e o `NotificationController` gerencia somente notificações.

Portanto, a configuração e a consulta de lembretes estão implementadas na camada de serviço, mas não estão disponíveis diretamente pela API REST atual.

Isso não impede o funcionamento do processamento automático dos lembretes já cadastrados.

## 16. Persistência e repositórios

### TaskReminderRepository

Responsável pelas operações relacionadas aos lembretes.

Entre seus métodos estão:

- `findByTaskId()`
- `findByTaskIdAndStatus()`
- `findByTaskIdAndReminderType()`
- `findByTaskIdAndReminderTypeAndStatusNot()`
- `existsByTaskIdAndReminderType()`
- `findByIdForUpdate()`
- `findDueReminders()`
- `findDueRemindersForUpdate()`

O método `findByIdForUpdate()` utiliza bloqueio pessimista.

O método `findDueReminders()` recupera os lembretes pendentes cujo horário de envio chegou.

### NotificationRepository

Responsável pelas operações relacionadas às notificações.

Entre seus métodos estão:

- Consultas paginadas por usuário.
- Consultas de notificações lidas e não lidas.
- `findByIdAndUserId()`
- `countByUserIdAndReadAtIsNull()`
- `existsByReminderIdAndUserId()`
- `markAllAsRead()`
- `deleteByIdAndUserId()`
- `deleteAllByUserId()`

As consultas são sempre limitadas ao usuário autenticado.

## 17. Considerações sobre o banco de dados

As tabelas envolvidas são:

- `task_reminders`
- `notifications`
- `recurrence_series_reminder_types`

A tabela `recurrence_series_reminder_types` armazena os tipos de lembrete configurados para uma série recorrente.

A tabela `task_reminders` armazena os lembretes individuais de cada tarefa.

A tabela `notifications` armazena as notificações geradas.

Uma particularidade do esquema atual é que `task_reminders.task_id` possui mapeamento de relacionamento na entidade JPA, mas não possui uma chave estrangeira correspondente na migração do banco.

Já `notifications.task_id` é um campo numérico simples, sem relacionamento JPA ou chave estrangeira para tarefas.

O relacionamento entre notificações e lembretes é opcional, permitindo notificações originadas de outros eventos.

A migração V14 também modificou a unicidade dos lembretes para permitir a criação de um novo registro após o cancelamento de um anterior do mesmo tipo.

## 18. Resumo do fluxo completo

O funcionamento geral pode ser resumido em três etapas.

### Etapa 1 — Configuração

O `TaskReminderService` recebe os tipos desejados, verifica o responsável pela tarefa, calcula os horários e persiste os lembretes pendentes.

### Etapa 2 — Agendamento

O `TaskReminderScheduler` executa periodicamente, consulta os lembretes vencidos e encaminha cada registro para processamento.

### Etapa 3 — Notificação

O `TaskReminderProcessingService` bloqueia o registro, verifica sua validade, cria a notificação e marca o lembrete como enviado.

Depois disso, o usuário pode consultar e gerenciar suas notificações pela API REST.

## 19. Observações técnicas

Alguns pontos merecem atenção na evolução do projeto:

1. **Exposição da configuração de lembretes:** implementar endpoints REST para permitir que o usuário configure e consulte seus lembretes sem acesso direto à camada de serviço.

2. **Fuso horário:** manter o uso consistente de `Instant` para persistência e conversões baseadas no fuso horário da tarefa ou da série.

3. **Agendamento em múltiplas instâncias:** caso a aplicação seja executada em várias instâncias, avaliar um mecanismo de coordenação para evitar que diferentes instâncias processem os mesmos lembretes simultaneamente.

4. **Falhas no processamento:** acompanhar os logs de exceção do agendador e considerar mecanismos adicionais de recuperação para falhas persistentes.

5. **Consistência dos relacionamentos:** avaliar a ausência de chave estrangeira em `task_reminders.task_id`, considerando a integridade referencial do banco.

6. **Validação da configuração:** avaliar se uma configuração vazia de tipos de lembrete deve ser aceita ou se deve representar explicitamente a remoção de todos os lembretes.

---

**Documento:** `docs/11-lembretes.md`  
**Módulo:** Lembretes e notificações  
**Projeto:** Fluxora