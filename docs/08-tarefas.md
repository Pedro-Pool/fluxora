# 08. Gerenciamento de Tarefas

## 1. Visão geral

O módulo de tarefas é uma das partes centrais do Fluxora. Ele permite que os membros de um projeto organizem atividades, definam responsáveis, acompanhem prazos, controlem o andamento e consultem indicadores de produtividade.

Cada tarefa pertence obrigatoriamente a um projeto e possui um usuário responsável pela execução, além do usuário que realizou sua criação.

O gerenciamento é implementado principalmente pelas seguintes classes:

- `TaskController`: disponibiliza os endpoints REST.
- `TaskService`: concentra as regras de negócio.
- `Task`: representa a entidade de tarefa.
- `TaskRepository`: realiza consultas e operações de persistência.
- `TaskRequest`: define os dados recebidos nas operações de criação e atualização.
- `TaskResponse`: define os dados retornados pela API.
- `TaskHistoryService` e `TaskHistoryRepository`: participam do registro e da consulta do histórico.
- `CategoryService`: gerencia a associação entre tarefas e categorias.

Funcionalidades relacionadas possuem documentação própria:

- Subtarefas e checklists: `09-subtarefas-e-checklists.md`.
- Tarefas recorrentes: `10-tarefas-recorrentes.md`.
- Lembretes: `11-lembretes.md`.
- Dependências entre tarefas: `12-dependencias.md`.

## 2. Modelo de dados

A entidade `Task` é persistida na tabela `tasks`.

### 2.1. Atributos

| Campo | Tipo | Descrição |
|---|---|---|
| `id` | Long | Identificador da tarefa. |
| `title` | String | Título, obrigatório, máximo de 150 caracteres. |
| `description` | String | Descrição, máximo de 1.000 caracteres. |
| `status` | TaskStatus | Estado atual da tarefa. |
| `priority` | TaskPriority | Prioridade da tarefa. |
| `parentTask` | Task | Tarefa principal, quando a tarefa é uma subtarefa. |
| `subtasks` | Set<Task> | Subtarefas associadas. |
| `dueDate` | LocalDate | Data limite. |
| `dueTime` | LocalTime | Horário limite. |
| `createdAt` | LocalDateTime | Data e hora de criação. |
| `updateAt` | LocalDateTime | Data e hora da última atualização. |
| `completedAt` | LocalDateTime | Data e hora da conclusão. |
| `project` | Project | Projeto ao qual a tarefa pertence. |
| `assignee` | User | Usuário responsável pela tarefa. |
| `createdBy` | User | Usuário que criou a tarefa. |
| `categories` | Set<Category> | Categorias associadas. |
| `recurrenceSeries` | RecurrenceSeries | Série de recorrência, quando aplicável. |
| `recurrenceSequence` | Integer | Número da ocorrência na série. |
| `dueTime` | LocalTime | Horário limite. |
| `nextOccurrenceGenerated` | boolean | Indica se a próxima ocorrência já foi gerada. |
| `timezone` | String | Fuso horário utilizado pela tarefa. |

O campo `timezone` possui como valor inicial `America/Sao_Paulo`.

Os campos `createdAt` e `updateAt` são preenchidos automaticamente por callbacks JPA:

- `@PrePersist`: inicializa a criação e a última atualização.
- `@PreUpdate`: atualiza o horário da última modificação.

O campo `completedAt` é preenchido quando a tarefa é concluída e limpo quando ela é reaberta ou cancelada.

### 2.2. Relacionamentos

Uma tarefa possui os seguintes relacionamentos principais:

- Projeto: relacionamento obrigatório com `Project`.
- Responsável: relacionamento opcional com `User` na entidade, embora a criação pelo serviço exija um responsável.
- Criador: relacionamento obrigatório com `User`.
- Categorias: relacionamento muitos-para-muitos por meio da tabela `task_categories`.
- Subtarefas: relacionamento autorreferenciado com outras tarefas.
- Recorrência: relacionamento opcional com `RecurrenceSeries`.

Além desses relacionamentos, as tarefas podem participar de dependências, possuir comentários, registros de histórico e lembretes.

## 3. Estados das tarefas

Os estados são definidos pelo enum `TaskStatus`:

| Estado | Significado |
|---|---|
| `TODO` | Tarefa pendente, ainda não iniciada ou reaberta. |
| `IN_PROGRESS` | Tarefa em andamento. |
| `DONE` | Tarefa concluída. |
| `CANCELED` | Tarefa cancelada. |

O estado inicial definido na entidade é `TODO`.

A classe `Task` disponibiliza métodos específicos para controlar os estados:

- `completed()`: altera o estado para `DONE` e registra `completedAt`.
- `reopen()`: altera o estado para `TODO` e limpa `completedAt`.
- `cancel()`: altera o estado para `CANCELED` e limpa `completedAt`.

**Observação:** o método `reopen()` sempre retorna a tarefa para `TODO`. Portanto, mesmo quando uma tarefa anteriormente estava em `IN_PROGRESS`, sua reabertura por esse método resulta em `TODO`.

## 4. Prioridades

As prioridades são definidas pelo enum `TaskPriority`:

| Prioridade | Significado |
|---|---|
| `LOW` | Baixa. |
| `MEDIUM` | Média. |
| `HIGH` | Alta. |
| `URGENT` | Urgente. |

O valor inicial definido na entidade é `MEDIUM`.

## 5. Criação de tarefas

**Endpoint:**

`POST /api/projects/{projectId}/tasks`

A criação recebe um objeto `TaskRequest`.

### 5.1. Campos da requisição

| Campo | Obrigatório | Descrição |
|---|---|---|
| `title` | Sim | Título da tarefa. |
| `description` | Não | Descrição. |
| `status` | Não | Estado inicial. |
| `priority` | Não | Prioridade. |
| `dueDate` | Não | Data limite. |
| `dueTime` | Não | Horário limite. |
| `assigneeId` | Sim, na regra do serviço | Identificador do responsável. |
| `recurrence` | Não | Configuração de recorrência. |
| `dependencyTaskIds` | Não | Identificadores das tarefas das quais a nova tarefa depende. |

O DTO aplica validações de título e descrição:

- Título obrigatório e não vazio.
- Título limitado a 150 caracteres.
- Descrição limitada a 1.000 caracteres.
- IDs das dependências não podem ser nulos.
- Configuração de recorrência submetida à validação aninhada e à validação personalizada `ValidTaskRecurrence`.

### 5.2. Regras de criação

O `TaskService` executa as seguintes operações:

1. Localiza o usuário autenticado pelo e-mail.
2. Verifica se o usuário pertence ao projeto.
3. Obtém o projeto por meio da associação do usuário.
4. Bloqueia o registro do projeto para atualização durante a operação.
5. Valida as dependências informadas.
6. Verifica se o responsável foi informado.
7. Confirma que o responsável existe e pertence ao projeto.
8. Cria a entidade `Task`.
9. Associa a tarefa ao projeto.
10. Registra o usuário criador.
11. Define o responsável.
12. Atualiza os dados de planejamento.
13. Define o fuso horário inicial com base no usuário.
14. Aplica o estado inicial, quando informado.
15. Configura a recorrência, quando informada.
16. Persiste a tarefa e suas dependências.
17. Registra a ação `CREATED` no histórico.

A criação retorna HTTP `201 Created`, acompanhado de um `TaskResponse`.

### 5.3. Responsável obrigatório

Embora `assigneeId` não possua `@NotNull` no DTO, o serviço exige seu preenchimento.

Se o responsável não for informado, a operação lança `IllegalArgumentException`.

O responsável também precisa ser membro do projeto. Caso contrário, a operação retorna HTTP `400 Bad Request`.

## 6. Consulta de tarefas

### 6.1. Listagem por projeto

**Endpoint:**

`GET /api/projects/{projectId}/tasks`

A listagem é paginada e permite aplicar filtros.

| Parâmetro | Obrigatório | Descrição |
|---|---|---|
| `status` | Não | Filtra pelo estado. |
| `priority` | Não | Filtra pela prioridade. |
| `dueDateFrom` | Não | Data inicial do período. |
| `dueDateTo` | Não | Data final do período. |
| `categoryId` | Não | Identificador da categoria. |
| `page` | Não | Número da página. |
| `size` | Não | Quantidade de registros por página. |
| `sortBy` | Não | Campo utilizado para ordenação. |
| `direction` | Não | Direção da ordenação. |

Valores padrão:

| Parâmetro | Valor padrão |
|---|---|
| `page` | `0` |
| `size` | `10` |
| `sortBy` | `createdAt` |
| `direction` | `desc` |

Campos permitidos para ordenação:

- `title`
- `status`
- `priority`
- `dueDate`
- `createdAt`
- `updatedAt`
- `completedAt`


A direção aceita os valores reconhecidos por `Sort.Direction`, normalmente `asc` e `desc`.

Validações realizadas pelo controlador:

- `page` não pode ser negativo.
- `size` deve ser maior que zero.
- A direção precisa ser válida.
- O campo de ordenação precisa estar na lista permitida.

O serviço também verifica se `dueDateFrom` é anterior ou igual a `dueDateTo`.

Se os filtros de data forem incompatíveis, a API retorna HTTP `400 Bad Request`.

A consulta considera somente tarefas de projetos dos quais o usuário autenticado participa.

### 6.2. Consulta por identificador

**Endpoint:**

`GET /api/tasks/{id}`

Retorna uma tarefa específica.

O serviço verifica se o usuário autenticado pertence ao projeto da tarefa. Caso contrário, a tarefa não é disponibilizada.

Se a tarefa não for encontrada ou não estiver acessível, é lançada `TaskNotFoundException`.

### 6.3. Tarefas atrasadas

**Endpoint:**

`GET /api/tasks/overdue`

Retorna tarefas cuja data limite é anterior à data atual.

São excluídas tarefas com estado:

- `DONE`
- `CANCELED`

A consulta considera todos os projetos dos quais o usuário participa e retorna os resultados de forma paginada.

### 6.4. Tarefas com vencimento hoje

**Endpoint:**

`GET /api/tasks/due-today`

Retorna tarefas cuja data limite corresponde à data atual.

Tarefas concluídas ou canceladas são excluídas.

A consulta é paginada e considera os projetos dos quais o usuário participa.

### 6.5. Próximas tarefas

**Endpoint:**

`GET /api/tasks/upcoming`

Parâmetro:

- `days`: quantidade de dias a considerar, com valor padrão `7`.

A consulta considera tarefas com vencimento entre a data atual e a data obtida pela soma da quantidade de dias informada.

Tarefas concluídas e canceladas são excluídas.

O valor de `days` precisa ser maior que zero. Caso contrário, a API retorna HTTP `400 Bad Request`.

A consulta também é paginada.

### 6.6. Estatísticas

**Endpoint:**

`GET /api/tasks/statistics`

Retorna indicadores agregados das tarefas pertencentes aos projetos dos quais o usuário participa.

A resposta utiliza `TaskStatisticsResponse`:

| Campo | Descrição |
|---|---|
| `totalTasks` | Quantidade total de tarefas. |
| `pendingTasks` | Quantidade de tarefas em `TODO`. |
| `inProgressTasks` | Quantidade de tarefas em `IN_PROGRESS`. |
| `completedTasks` | Quantidade de tarefas em `DONE`. |
| `canceledTasks` | Quantidade de tarefas em `CANCELED`. |
| `overdueTasks` | Quantidade de tarefas atrasadas e ainda não concluídas ou canceladas. |

As estatísticas são calculadas diretamente por uma consulta JPQL no `TaskRepository`.

## 7. Atualização de tarefas

**Endpoint:**

`PUT /api/tasks/{id}`

A atualização recebe um `TaskRequest`.

Os campos utilizados pelo serviço são:

- Título.
- Descrição.
- Estado.
- Prioridade.
- Data limite.
- Horário limite.
- Responsável.

A configuração de recorrência e a lista de dependências recebidas no DTO não são utilizadas pelo método `update()`.

Para modificar uma ocorrência de recorrência existe um endpoint específico, documentado em `10-tarefas-recorrentes.md`.

### 7.1. Regras de atualização

O serviço:

1. Localiza o usuário autenticado.
2. Verifica se a tarefa pertence a um projeto do qual ele participa.
3. Valida o responsável, caso um novo `assigneeId` seja informado.
4. Atualiza os detalhes e o planejamento.
5. Registra alterações relevantes no histórico.
6. Trata mudanças de estado.
7. Cancela ou reprograma lembretes pendentes quando necessário.
8. Atualiza o destinatário dos lembretes pendentes quando o responsável muda.

Se `assigneeId` não for informado, o responsável atual é mantido.

### 7.2. Histórico de alterações

O serviço registra alterações relacionadas a:

- Título.
- Descrição.
- Estado.
- Prioridade.
- Data limite.
- Horário limite.
- Responsável.

As ações utilizadas incluem:

- `UPDATED`
- `COMPLETED`
- `CANCELED`
- `REOPENED`
- `ASSIGNED`

O histórico armazena o campo alterado, o valor anterior e o novo valor, quando aplicável.

A consulta do histórico é tratada pelo módulo próprio de histórico de tarefas.

## 8. Conclusão de tarefas

**Endpoint:**

`PATCH /api/tasks/{id}/complete`

A operação altera o estado da tarefa para `DONE`.

Antes da conclusão, o serviço valida se existem dependências pendentes.

Caso existam, a conclusão é impedida e a API retorna HTTP `409 Conflict`.

Quando a conclusão ocorre efetivamente:

- O estado passa para `DONE`.
- `completedAt` recebe a data e hora atuais.
- Lembretes pendentes são cancelados.
- Um registro de histórico é criado.
- Tarefas dependentes que ficaram desbloqueadas podem gerar notificações.
- Se a tarefa pertencer a uma série recorrente, a próxima ocorrência pode ser gerada.

A geração de ocorrências recorrentes é detalhada no documento de recorrência.

## 9. Reabertura de tarefas

**Endpoint:**

`PATCH /api/tasks/{id}/reopen`

A operação utiliza o método `reopen()` da entidade.

O resultado é:

- Estado alterado para `TODO`.
- `completedAt` limpo.
- Registro de histórico criado quando o estado realmente muda.

A operação não altera o responsável, a prioridade ou o prazo.

## 10. Cancelamento de tarefas

**Endpoint:**

`PATCH /api/tasks/{id}/cancel`

Parâmetro opcional:

- `scope`: escopo do cancelamento de uma tarefa recorrente.

Para tarefas comuns, o serviço altera o estado para `CANCELED`.

Para tarefas pertencentes a uma série recorrente, o parâmetro `scope` é obrigatório.

A ausência do escopo provoca `IllegalArgumentException`.

O cancelamento de ocorrências e de séries é detalhado em `10-tarefas-recorrentes.md`.

Quando o cancelamento ocorre:

- O estado passa para `CANCELED`.
- `completedAt` é limpo.
- Lembretes pendentes são cancelados.
- O histórico registra a alteração quando o estado realmente muda.

## 11. Exclusão de tarefas

**Endpoint:**

`DELETE /api/tasks/{id}`

A exclusão é realizada pelo `TaskService`.

O serviço:

1. Localiza o usuário autenticado.
2. Verifica o acesso à tarefa por meio da participação no projeto.
3. Bloqueia o projeto para atualização.
4. Recupera a tarefa e suas subtarefas.
5. Identifica tarefas que dependem da tarefa excluída ou de suas subtarefas.
6. Registra a ação `DELETED` no histórico da tarefa principal e das subtarefas.
7. Cancela os lembretes pendentes dessas tarefas.
8. Persiste o histórico antes da exclusão.
9. Limpa o contexto de persistência.
10. Exclui a tarefa.
11. Verifica tarefas que podem ter ficado desbloqueadas e envia notificações quando as condições são atendidas.

A exclusão da tarefa principal também envolve suas subtarefas, conforme o relacionamento e as regras de persistência.

Os registros de histórico são preservados para manter a rastreabilidade das exclusões.

## 12. Associação de categorias

As categorias são associadas às tarefas por meio de `CategoryService`.

### Adicionar categoria

`PUT /api/tasks/{tasksId}/categories/{categoryId}`

Associa uma categoria à tarefa.

Retorna HTTP `204 No Content`.

### Remover categoria

`DELETE /api/tasks/{tasksId}/categories/{categoryId}`

Remove a associação entre categoria e tarefa.

Retorna HTTP `204 No Content`.

A implementação das regras de associação pertence ao `CategoryService`, e a relação entre tarefas e categorias é persistida pela tabela `task_categories`.

## 13. Segurança e autorização

Todas as operações de tarefas exigem autenticação.

O controlador obtém a identidade do usuário por meio de:

`authentication.getName()`

Esse valor é encaminhado aos métodos do serviço.

As consultas e operações são limitadas aos projetos dos quais o usuário autenticado participa.

O módulo não estabelece restrições diferentes de gerenciamento de tarefas para os papéis `OWNER`, `ADMIN` e `MEMBER`. A validação principal é a participação no projeto.

Regras específicas de gerenciamento de membros e permissões de projeto estão documentadas em `07-projetos.md`.

## 14. Transações

O `TaskService` utiliza:

`@Transactional(readOnly = true)`

no nível da classe.

Operações que modificam dados utilizam `@Transactional`, incluindo:

- Criação.
- Atualização.
- Alteração de ocorrência recorrente.
- Conclusão.
- Reabertura.
- Cancelamento.
- Exclusão.

A utilização de transações permite que alterações na tarefa, registros de histórico e operações relacionadas sejam executados dentro do mesmo contexto transacional.

Algumas operações também utilizam bloqueio pessimista do projeto por meio de `findByIdForUpdate`, ajudando a coordenar alterações concorrentes relacionadas às tarefas.

## 15. Endpoints disponíveis

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/projects/{projectId}/tasks` | Criar tarefa. |
| GET | `/api/projects/{projectId}/tasks` | Listar tarefas do projeto com filtros e paginação. |
| GET | `/api/tasks/{id}` | Consultar tarefa. |
| GET | `/api/tasks/overdue` | Listar tarefas atrasadas. |
| GET | `/api/tasks/due-today` | Listar tarefas com vencimento hoje. |
| GET | `/api/tasks/upcoming` | Listar próximas tarefas. |
| GET | `/api/tasks/statistics` | Consultar estatísticas. |
| PUT | `/api/tasks/{id}` | Atualizar tarefa. |
| PATCH | `/api/tasks/{id}/recurrence` | Atualizar ocorrência recorrente. |
| PATCH | `/api/tasks/{id}/complete` | Concluir tarefa. |
| PATCH | `/api/tasks/{id}/reopen` | Reabrir tarefa. |
| PATCH | `/api/tasks/{id}/cancel` | Cancelar tarefa. |
| DELETE | `/api/tasks/{id}` | Excluir tarefa. |
| PUT | `/api/tasks/{tasksId}/categories/{categoryId}` | Associar categoria. |
| DELETE | `/api/tasks/{tasksId}/categories/{categoryId}` | Remover categoria. |

## 16. Considerações técnicas

Alguns aspectos merecem atenção durante a evolução do módulo:

1. **Ordenação:** a entidade possui o atributo `updateAt`, enquanto o controlador permite `updatedAt`. É necessário verificar a compatibilidade desse campo com o mecanismo de ordenação do Spring Data.
2. **Responsável obrigatório:** a obrigatoriedade de `assigneeId` está implementada no serviço, mas não declarada com `@NotNull` no DTO.
3. **Resposta da API:** `TaskResponse` não expõe todos os atributos da entidade, como `dueTime`, `timezone`, `parentTask`, categorias e informações de recorrência.
4. **Atualização:** o método `update()` não altera dependências nem configura recorrência; essas funcionalidades possuem fluxos específicos.
5. **Estatísticas:** os indicadores são calculados considerando os projetos dos quais o usuário participa, e não apenas tarefas atribuídas diretamente a ele.
6. **Exclusão:** o serviço registra o histórico antes de excluir a tarefa, preservando informações importantes para auditoria.
7. **Transições:** a validação de dependências impede iniciar ou concluir tarefas que ainda possuam dependências pendentes.

## 17. Resumo

O módulo de tarefas concentra o gerenciamento operacional do Fluxora.

Ele permite criar, consultar, filtrar, atualizar, concluir, reabrir, cancelar e excluir tarefas, além de gerenciar categorias, responsáveis, prazos e prioridades.

Sua implementação integra diferentes módulos do sistema, especialmente projetos, usuários, histórico, recorrência, lembretes, subtarefas e dependências.

Essa integração transforma as tarefas na unidade central de organização e acompanhamento do trabalho dentro dos projetos.