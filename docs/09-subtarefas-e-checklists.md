# 09 — Subtarefas e checklists

## 1. Visão geral

O Fluxora permite dividir uma tarefa principal em subtarefas, facilitando a organização de atividades menores que compõem uma entrega maior.

Cada subtarefa é armazenada como uma entidade `Task`, relacionada à tarefa principal por meio de uma associação hierárquica.

A implementação permite:

- Criar subtarefas vinculadas a uma tarefa principal.
- Listar subtarefas de forma paginada.
- Atualizar informações e o estado de uma subtarefa.
- Atribuir subtarefas a membros do projeto.
- Registrar alterações no histórico.
- Sincronizar o status da tarefa principal conforme o estado de suas subtarefas.

Embora o nome deste documento mencione checklists, a implementação atual utiliza subtarefas como mecanismo de decomposição das tarefas. Não existe uma entidade independente de checklist ou de item de checklist.

## 2. Estrutura da implementação

As principais classes envolvidas são:

| Camada | Classe | Responsabilidade |
|---|---|---|
| Controller | `SubtaskController` | Disponibiliza os endpoints REST |
| Service | `SubtaskService` | Implementa as regras de negócio |
| Mapper | `SubtaskMapper` | Converte `Task` em `SubtaskResponse` |
| Entity | `Task` | Representa tanto tarefas principais quanto subtarefas |
| Repository | `TaskRepository` | Consulta e persiste tarefas e subtarefas |
| Repository | `TaskHistoryRepository` | Persiste o histórico de alterações |
| DTO Request | `SubtaskRequest` | Dados para criação |
| DTO Request | `SubtaskUpdateRequest` | Dados para atualização |
| DTO Response | `SubtaskResponse` | Dados retornados pela API |

## 3. Modelo de dados

As subtarefas não possuem uma tabela própria. Elas são armazenadas na tabela `tasks`, utilizando a relação entre uma tarefa e sua tarefa principal.

Na entidade `Task`, essa relação é representada pelos atributos:

- `parentTask`: referência à tarefa principal.
- `subtasks`: coleção de subtarefas vinculadas à tarefa.

Uma tarefa sem `parentTask` é considerada uma tarefa principal. Uma tarefa com `parentTask` preenchido é considerada uma subtarefa.

A relação é hierárquica e permite apenas um nível de subtarefas: uma subtarefa não pode possuir outras subtarefas.

### 3.1. Regras da hierarquia

A implementação aplica as seguintes regras:

- Uma tarefa principal pode possuir várias subtarefas.
- Uma subtarefa pertence a uma tarefa principal.
- Uma subtarefa não pode possuir outras subtarefas.
- A subtarefa pertence ao mesmo projeto da tarefa principal.
- A exclusão da tarefa principal também remove suas subtarefas, conforme o relacionamento configurado no banco de dados.

A entidade `Task` também possui validações no método `addSubtask`, impedindo que uma tarefa já vinculada a outra tarefa principal seja adicionada novamente.

## 4. Endpoints

Todos os endpoints estão sob o caminho:

`/api/tasks/{taskId}/subtasks`

O parâmetro `taskId` identifica a tarefa principal.

| Método | Endpoint | Descrição | Resposta |
|---|---|---|---|
| POST | `/api/tasks/{taskId}/subtasks` | Cria uma subtarefa | 201 Created |
| GET | `/api/tasks/{taskId}/subtasks` | Lista as subtarefas | 200 OK |
| PUT | `/api/tasks/{taskId}/subtasks/{subtaskId}` | Atualiza uma subtarefa | 200 OK |

Todos os endpoints exigem autenticação. O usuário autenticado é identificado por meio de `authentication.getName()` e sua autorização é verificada no serviço.

Não existe atualmente um endpoint específico para excluir uma subtarefa.

## 5. Criação de subtarefas

### 5.1. Requisição

Endpoint:

`POST /api/tasks/{taskId}/subtasks`

Exemplo de corpo:

```json
{
  "title": "Implementar validação dos campos",
  "description": "Adicionar validações aos dados recebidos pela API"
}
```

O DTO `SubtaskRequest` possui os seguintes campos:

| Campo | Tipo | Validação |
|---|---|---|
| title | String | Obrigatório, máximo de 150 caracteres |
| description | String | Opcional, máximo de 1000 caracteres |

### 5.2. Fluxo de criação

O método `SubtaskService.create()` executa as seguintes etapas:

1. Localiza o usuário autenticado pelo e-mail.
2. Busca a tarefa principal verificando se o usuário pertence ao projeto.
3. Retorna erro caso a tarefa principal não exista ou não esteja acessível.
4. Verifica se a tarefa informada já é uma subtarefa.
5. Cria uma nova entidade `Task`.
6. Associa a subtarefa ao mesmo projeto da tarefa principal.
7. Define o usuário autenticado como criador.
8. Copia para a subtarefa o responsável atualmente atribuído à tarefa principal.
9. Vincula a subtarefa à tarefa principal.
10. Salva a subtarefa.
11. Registra a criação no histórico.

A subtarefa recebe os valores padrão definidos pela entidade `Task`, incluindo status `TODO` e prioridade `MEDIUM`.

### 5.3. Efeito sobre a tarefa principal

Se a tarefa principal estiver com status `DONE`, a criação de uma nova subtarefa provoca sua reabertura.

Nesse caso:

- O status da tarefa principal passa para `TODO`.
- Uma entrada `REOPENED` é registrada no histórico da tarefa principal.

A criação de uma subtarefa não altera automaticamente o status de uma tarefa principal que esteja em outros estados.

## 6. Listagem de subtarefas

Endpoint:

`GET /api/tasks/{taskId}/subtasks`

A listagem utiliza paginação do Spring Data por meio de `Pageable`.

O serviço:

1. Localiza o usuário autenticado.
2. Verifica se ele possui acesso à tarefa principal.
3. Impede a utilização de uma subtarefa como se fosse uma tarefa principal.
4. Consulta as subtarefas pelo identificador da tarefa principal.
5. Converte os resultados para `SubtaskResponse`.

O retorno é um objeto `Page<SubtaskResponse>`, contendo os registros e os metadados de paginação.

## 7. Atualização de subtarefas

Endpoint:

`PUT /api/tasks/{taskId}/subtasks/{subtaskId}`

Exemplo de requisição:

```json
{
  "title": "Implementar validação dos campos",
  "description": "Validar os dados de entrada e as mensagens de erro",
  "status": "IN_PROGRESS",
  "priority": "HIGH",
  "dueDate": "2026-12-20",
  "assigneeId": 2
}
```

### 7.1. Campos disponíveis

| Campo | Tipo | Regra |
|---|---|---|
| title | String | Obrigatório, máximo de 150 caracteres |
| description | String | Opcional, máximo de 1000 caracteres |
| status | TaskStatus | Opcional |
| priority | TaskPriority | Opcional |
| dueDate | LocalDate | Opcional |
| assigneeId | Long | Opcional |

### 7.2. Validação de acesso

Antes de atualizar, o serviço verifica:

- Se o usuário autenticado existe.
- Se a tarefa principal pertence a um projeto do qual o usuário é membro.
- Se a tarefa informada é realmente uma tarefa principal.
- Se a subtarefa existe e está acessível ao usuário.
- Se a subtarefa pertence à tarefa principal indicada na URL.

Caso a subtarefa não pertença à tarefa principal informada, o serviço retorna `TaskNotFoundException`.

### 7.3. Responsável

A atualização permite alterar o responsável pela subtarefa.

O método `findAssigneeForProject()` verifica se:

- O usuário indicado como responsável existe.
- O usuário pertence ao projeto da tarefa principal.

Se o responsável não for encontrado, a API retorna `404 Not Found`.

Se o usuário existir, mas não pertencer ao projeto, retorna `400 Bad Request`.

Quando `assigneeId` é `null`, a subtarefa fica sem responsável.

### 7.4. Status

A atualização aceita os estados definidos por `TaskStatus`:

- `TODO`
- `IN_PROGRESS`
- `DONE`
- `CANCELED`

Os comportamentos são:

| Status solicitado | Comportamento |
|---|---|
| TODO | Reabre a subtarefa |
| IN_PROGRESS | Reabre e define o status como em andamento |
| DONE | Conclui a subtarefa |
| CANCELED | Cancela a subtarefa |

Quando ocorre uma mudança de status, o serviço registra a ação correspondente no histórico:

- `COMPLETED`, ao concluir.
- `CANCELED`, ao cancelar.
- `REOPENED`, ao reabrir.

A conclusão atualiza o campo `completedAt`. A reabertura e o cancelamento removem esse registro, conforme os métodos da entidade `Task`.

### 7.5. Prioridade e data de vencimento

A prioridade pode ser atualizada utilizando os valores de `TaskPriority`:

- `LOW`
- `MEDIUM`
- `HIGH`
- `URGENT`

A data de vencimento é armazenada no campo `dueDate`.

O serviço registra alterações de prioridade e data de vencimento no histórico quando detecta diferenças entre os valores anteriores e os novos.

**Atenção ao comportamento do PUT:** a prioridade só é alterada quando um valor não nulo é informado. Já a data de vencimento é atribuída diretamente a partir da requisição. Portanto, enviar `dueDate` como `null` pode remover uma data anteriormente definida.

## 8. Sincronização do status da tarefa principal

Um dos comportamentos importantes da implementação é a sincronização automática do status da tarefa principal com suas subtarefas.

Essa lógica está no método privado `synchronizeParentStatus()`.

O serviço considera pendentes as subtarefas cujo status não seja `DONE` nem `CANCELED`.

### 8.1. Conclusão automática

Quando não existem subtarefas pendentes e a tarefa principal ainda não está concluída, ela é marcada como `DONE`.

O serviço também registra a conclusão no histórico da tarefa principal.

### 8.2. Reabertura automática

Quando existe pelo menos uma subtarefa pendente e a tarefa principal está com status `DONE`, ela é reaberta.

O novo status passa a ser `TODO`, e uma entrada `REOPENED` é registrada no histórico.

### 8.3. Tarefa principal cancelada

Se a tarefa principal estiver com status `CANCELED`, o método de sincronização não altera seu estado.

Essa verificação impede que a atualização de uma subtarefa modifique automaticamente uma tarefa principal cancelada.

### 8.4. Resumo das regras

| Situação das subtarefas | Status da tarefa principal |
|---|---|
| Todas concluídas ou canceladas | `DONE`, se ainda não estiver concluída |
| Existe pelo menos uma subtarefa pendente | `TODO`, se a tarefa principal estiver `DONE` |
| Tarefa principal cancelada | Permanece `CANCELED` |

Atenção: subtarefas canceladas não são consideradas pendentes. Portanto, se todas as subtarefas estiverem concluídas ou canceladas, a tarefa principal poderá ser concluída automaticamente.

## 9. Histórico de alterações

As operações de criação e atualização geram registros em `task_history`.

Na criação, é registrada a ação `CREATED`.

Durante a atualização, o serviço pode registrar alterações nos seguintes campos:

| Campo | Ação registrada |
|---|---|
| title | UPDATED |
| description | UPDATED |
| status | COMPLETED, CANCELED ou REOPENED |
| priority | UPDATED |
| dueDate | UPDATED |
| assignee | ASSIGNED |

As mudanças automáticas no status da tarefa principal também são registradas.

Isso permite acompanhar tanto as alterações realizadas diretamente na subtarefa quanto os efeitos provocados na tarefa principal.

## 10. DTO de resposta

A API retorna um `SubtaskResponse` com os seguintes campos:

| Campo | Tipo | Descrição |
|---|---|---|
| id | Long | Identificador da subtarefa |
| title | String | Título |
| description | String | Descrição |
| status | TaskStatus | Estado atual |
| priority | TaskPriority | Prioridade |
| dueDate | LocalDate | Data de vencimento |
| parentTaskId | Long | Identificador da tarefa principal |
| assigneeId | Long | Identificador do responsável |
| createdAt | LocalDateTime | Data de criação |
| updatedAt | LocalDateTime | Data da última atualização |
| completedAt | LocalDateTime | Data de conclusão |

A conversão é realizada pelo método estático `SubtaskMapper.toResponse()`.

## 11. Segurança e autorização

A autorização das operações é baseada na participação do usuário no projeto da tarefa principal.

O serviço utiliza consultas que verificam a associação entre a tarefa e os membros do projeto.

Assim:

- Usuários autenticados que pertencem ao projeto podem acessar as subtarefas.
- Usuários que não pertencem ao projeto não conseguem acessar ou modificar suas subtarefas.
- O responsável atribuído à subtarefa precisa ser membro do mesmo projeto.

Não há diferenciação de permissões por papel (`OWNER`, `ADMIN` ou `MEMBER`) nas operações de subtarefas. A implementação verifica a participação no projeto, sem aplicar restrições específicas por papel.

## 12. Limitações da implementação atual

Algumas funcionalidades ainda não estão disponíveis:

- Não existe endpoint para excluir uma subtarefa individualmente.
- Não existe entidade independente para checklists e itens de checklist.
- Não existe suporte a subtarefas aninhadas.
- A atualização não possui endpoint específico para cada campo: utiliza `PUT`.
- A resposta não inclui uma coleção de subtarefas, pois o relacionamento é consultado pelo endpoint próprio.
- A atualização de subtarefas não possui campos específicos para recorrência, dependências ou horário de vencimento.

Esses pontos representam possibilidades de evolução, não funcionalidades já implementadas.

## 13. Resumo

O módulo de subtarefas reutiliza a entidade `Task` e mantém a hierarquia por meio do relacionamento `parentTask`/`subtasks`.

A implementação oferece criação, listagem paginada e atualização, com validação de acesso baseada na participação no projeto.

Seu principal comportamento adicional é a sincronização automática do status da tarefa principal, além do registro das alterações no histórico.

Essa estrutura permite decompor tarefas maiores em atividades menores sem introduzir uma entidade ou tabela separada para subtarefas.