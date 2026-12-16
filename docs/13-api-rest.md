# 13. API REST

## 1. Visão geral

O Fluxora disponibiliza uma API REST para gerenciamento de usuários, projetos, tarefas e funcionalidades relacionadas.

A API foi desenvolvida com Spring Web e utiliza JSON como formato principal de comunicação.

As rotas seguem o padrão:

```text
/api/{recurso}
```

As operações utilizam os métodos HTTP convencionais:

| Método | Finalidade |
|---|---|
| GET | Consultar recursos |
| POST | Criar recursos |
| PUT | Atualizar ou substituir dados |
| PATCH | Atualizar parcialmente ou executar uma ação |
| DELETE | Remover recursos |

A maioria das rotas exige autenticação por JWT.

## 2. Endereço-base e formato das requisições

Durante o desenvolvimento local, a API pode ser acessada em:

```text
http://localhost:8080
```

Exemplo de rota completa:

```text
http://localhost:8080/api/projects
```

As requisições que enviam dados devem utilizar:

```http
Content-Type: application/json
```

As datas são representadas nos formatos ISO:

- `LocalDate`: `2026-12-16`
- `LocalTime`: `14:30:00`
- `LocalDateTime`: `2026-12-16T14:30:00`
- `Instant`: data e horário com referência UTC, normalmente representados com `Z`.

## 3. Autenticação

A autenticação utiliza JSON Web Tokens (JWT).

Duas rotas são públicas:

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/auth/register` | Registrar usuário |
| POST | `/api/auth/login` | Autenticar usuário |

As demais rotas exigem um token válido.

### 3.1. Registrar usuário

```http
POST /api/auth/register
```

Corpo:

```json
{
  "name": "João Silva",
  "email": "joao@email.com",
  "password": "senha123"
}
```

Validações:

- `name`: obrigatório, máximo de 100 caracteres.
- `email`: obrigatório, formato válido, máximo de 254 caracteres.
- `password`: obrigatório, entre 8 e 72 caracteres.

Resposta: `201 Created`.

Exemplo:

```json
{
  "id": 1,
  "name": "João Silva",
  "email": "joao@email.com",
  "creatAt": "2026-12-16T10:00:00"
}
```

A senha não é retornada.

### 3.2. Login

```http
POST /api/auth/login
```

Corpo:

```json
{
  "email": "joao@email.com",
  "password": "senha123"
}
```

Validações:

- E-mail obrigatório e válido.
- Senha obrigatória.

Resposta: `200 OK`.

Exemplo:

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 86400
}
```

O token deve ser enviado nas próximas requisições.

### 3.3. Envio do token

Cabeçalho HTTP:

```http
Authorization: Bearer SEU_TOKEN_JWT
```

Exemplo:

```http
GET /api/projects
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

O filtro JWT identifica o usuário autenticado e disponibiliza seu e-mail como principal da autenticação.

## 4. Usuários

As operações relacionadas aos usuários estão concentradas em `/api/auth`.

| Método | Endpoint | Descrição | Resposta |
|---|---|---|---|
| POST | `/api/auth/register` | Registrar usuário | 201 |
| POST | `/api/auth/login` | Realizar login | 200 |

Atualmente, não existem endpoints REST para:

- Consultar o próprio perfil.
- Listar usuários.
- Atualizar dados cadastrais.
- Alterar senha.
- Excluir conta.
- Atualizar fuso horário.

Essas funcionalidades não devem ser consideradas disponíveis apenas porque existem propriedades ou métodos correspondentes nas entidades e serviços.

## 5. Projetos

Prefixo:

```text
/api/projects
```

### 5.1. Criar projeto

```http
POST /api/projects
```

Corpo:

```json
{
  "name": "Projeto Fluxora",
  "description": "Projeto de gerenciamento de tarefas"
}
```

Validações:

- `name`: obrigatório, máximo de 100 caracteres.
- `description`: opcional, máximo de 1000 caracteres.

Resposta: `201 Created`.

O usuário autenticado é definido como proprietário inicial do projeto (`OWNER`).

### 5.2. Listar projetos

```http
GET /api/projects
```

Suporta paginação do Spring Data.

Exemplo:

```http
GET /api/projects?page=0&size=10&sort=createdAt,desc
```

Retorna os projetos dos quais o usuário autenticado participa.

Resposta: `200 OK`.

### 5.3. Consultar projeto

```http
GET /api/projects/{id}
```

Exemplo:

```http
GET /api/projects/1
```

Resposta: `200 OK`.

### 5.4. Atualizar projeto

```http
PATCH /api/projects/{id}
```

Corpo:

```json
{
  "name": "Projeto Fluxora Atualizado",
  "description": "Nova descrição"
}
```

Resposta: `200 OK`.

A operação exige permissão de proprietário (`OWNER`) ou administrador (`ADMIN`).

### 5.5. Excluir projeto

```http
DELETE /api/projects/{id}
```

Resposta: `204 No Content`.

A exclusão exige permissão `OWNER`.

A operação pode ser afetada por restrições de integridade referencial do banco de dados, especialmente pelos registros históricos de séries recorrentes.

## 6. Membros de projetos

Prefixo:

```text
/api/projects/{projectId}/members
```

### 6.1. Adicionar membro

```http
POST /api/projects/{projectId}/members
```

Corpo:

```json
{
  "email": "maria@email.com",
  "role": "MEMBER"
}
```

Papéis disponíveis:

- `OWNER`
- `ADMIN`
- `MEMBER`

Resposta: `201 Created`.

Regras principais:

- O usuário convidado precisa estar cadastrado.
- O membro não pode ser adicionado duas vezes ao mesmo projeto.
- Apenas `OWNER` e `ADMIN` podem adicionar membros.
- Um `ADMIN` pode adicionar somente usuários com papel `MEMBER`.
- Não é permitido adicionar outro `OWNER` por essa operação.

### 6.2. Listar membros

```http
GET /api/projects/{projectId}/members
```

Exemplo:

```http
GET /api/projects/1/members?page=0&size=10
```

Resposta: `200 OK`.

Retorna uma página de membros do projeto.

### 6.3. Alterar papel de membro

```http
PATCH /api/projects/{projectId}/members/{memberId}
```

Corpo:

```json
{
  "email": "maria@email.com",
  "role": "ADMIN"
}
```

Resposta: `200 OK`.

Observação: embora o DTO exija `email`, o serviço utiliza somente o campo `role` nessa operação.

Somente o proprietário pode alterar papéis. Não é permitido atribuir `OWNER` ou alterar o papel do proprietário atual.

### 6.4. Remover membro

```http
DELETE /api/projects/{projectId}/members/{memberId}
```

Resposta: `204 No Content`.

Somente o proprietário pode remover membros. O proprietário não pode ser removido por essa operação.

## 7. Categorias

Prefixo:

```text
/api/categories
```

As categorias permitem organizar tarefas.

### 7.1. Criar categoria

```http
POST /api/categories
```

Corpo:

```json
{
  "name": "Desenvolvimento"
}
```

Validações:

- Nome obrigatório.
- Máximo de 50 caracteres.

Resposta: `201 Created`.

### 7.2. Listar categorias

```http
GET /api/categories
```

Resposta: `200 OK`.

Retorna uma lista de categorias do usuário autenticado.

### 7.3. Consultar categoria

```http
GET /api/categories/{id}
```

Resposta: `200 OK`.

### 7.4. Renomear categoria

```http
PUT /api/categories/{id}
```

Corpo:

```json
{
  "name": "Planejamento"
}
```

Resposta: `200 OK`.

### 7.5. Excluir categoria

```http
DELETE /api/categories/{id}
```

Resposta: `204 No Content`.

### 7.6. Associar categoria a uma tarefa

```http
PUT /api/tasks/{tasksId}/categories/{categoryId}
```

Resposta: `204 No Content`.

### 7.7. Remover categoria de uma tarefa

```http
DELETE /api/tasks/{tasksId}/categories/{categoryId}
```

Resposta: `204 No Content`.

As operações de associação validam o acesso do usuário à tarefa e à categoria.

## 8. Tarefas

Prefixo principal:

```text
/api
```

As tarefas pertencem a projetos e podem possuir responsáveis, categorias, datas de vencimento, recorrência e dependências.

### 8.1. Criar tarefa

```http
POST /api/projects/{projectId}/tasks
```

Corpo básico:

```json
{
  "title": "Implementar autenticação",
  "description": "Criar fluxo de login e registro",
  "status": "TODO",
  "priority": "HIGH",
  "dueDate": "2026-12-20",
  "dueTime": "14:00:00",
  "assigneeId": 2
}
```

Campos:

| Campo | Obrigatório | Descrição |
|---|---|---|
| title | Sim | Título, máximo de 150 caracteres |
| description | Não | Descrição, máximo de 1000 caracteres |
| status | Não | Estado inicial |
| priority | Não | Prioridade |
| dueDate | Não | Data de vencimento |
| dueTime | Não | Horário de vencimento |
| assigneeId | Não | ID do responsável |
| recurrence | Não | Configuração de recorrência |
| dependencyTaskIds | Não | IDs das tarefas das quais depende |

Status disponíveis:

- `TODO`
- `IN_PROGRESS`
- `DONE`
- `CANCELED`

Prioridades disponíveis no enum da aplicação:

- `LOW`
- `MEDIUM`
- `HIGH`
- `URGENT`

Resposta: `201 Created`.

Regras importantes:

- O usuário precisa ser membro do projeto.
- O responsável, quando informado, precisa participar do projeto.
- Dependências precisam pertencer ao mesmo projeto.
- Uma tarefa com dependências pendentes não pode ser criada diretamente como `IN_PROGRESS` ou `DONE`.
- A recorrência exige configuração válida e data de vencimento compatível com a data inicial da série.

### 8.2. Listar tarefas de um projeto

```http
GET /api/projects/{projectId}/tasks
```

Parâmetros:

| Parâmetro | Obrigatório | Padrão | Descrição |
|---|---|---|---|
| status | Não | — | Filtrar por status |
| priority | Não | — | Filtrar por prioridade |
| dueDateFrom | Não | — | Data inicial do vencimento |
| dueDateTo | Não | — | Data final do vencimento |
| categoryId | Não | — | Filtrar por categoria |
| page | Não | 0 | Página |
| size | Não | 10 | Quantidade por página |
| sortBy | Não | createdAt | Campo de ordenação |
| direction | Não | desc | Direção |

Campos permitidos para ordenação:

- `title`
- `status`
- `priority`
- `dueDate`
- `createdAt`
- `updatedAt`
- `completedAt`

Direções:

- `asc`
- `desc`

Exemplo:

```http
GET /api/projects/1/tasks?status=TODO&priority=HIGH&page=0&size=10&sortBy=createdAt&direction=desc
```

As datas devem utilizar o formato `yyyy-MM-dd`.

Resposta: `200 OK`.

### 8.3. Consultar tarefa

```http
GET /api/tasks/{id}
```

Resposta: `200 OK`.

### 8.4. Listar tarefas atrasadas

```http
GET /api/tasks/overdue
```

Retorna tarefas vencidas conforme os critérios implementados no serviço.

Suporta paginação.

Resposta: `200 OK`.

### 8.5. Listar tarefas com vencimento hoje

```http
GET /api/tasks/due-today
```

Suporta paginação.

Resposta: `200 OK`.

### 8.6. Listar próximas tarefas

```http
GET /api/tasks/upcoming
```

Parâmetros:

| Parâmetro | Padrão | Descrição |
|---|---|---|
| days | 7 | Quantidade de dias da consulta |
| page | Configuração do Pageable | Página |
| size | Configuração do Pageable | Tamanho da página |

Exemplo:

```http
GET /api/tasks/upcoming?days=7&page=0&size=10
```

Resposta: `200 OK`.

### 8.7. Consultar estatísticas

```http
GET /api/tasks/statistics
```

Resposta: `200 OK`.

Exemplo:

```json
{
  "totalTasks": 30,
  "pendingTasks": 12,
  "inProgressTasks": 8,
  "completedTasks": 7,
  "canceledTasks": 3,
  "overdueTasks": 4
}
```

Os números são calculados considerando as tarefas acessíveis ao usuário nos projetos dos quais participa.

### 8.8. Atualizar tarefa

```http
PUT /api/tasks/{id}
```

Corpo:

```json
{
  "title": "Implementar autenticação JWT",
  "description": "Atualizar fluxo de autenticação",
  "status": "IN_PROGRESS",
  "priority": "HIGH",
  "dueDate": "2026-12-22",
  "dueTime": "15:30:00",
  "assigneeId": 2
}
```

Resposta: `200 OK`.

A operação atualiza os dados da tarefa e registra alterações no histórico.

Atenção: o endpoint utiliza `TaskRequest`, mas a implementação do serviço trata alguns campos de maneira diferente:

- `status` e `priority` nulos preservam os valores atuais.
- `assigneeId` nulo preserva o responsável atual.
- `dueDate` e `dueTime` são atribuídos diretamente e podem ser apagados quando enviados como `null` ou omitidos.
- Os campos `recurrence` e `dependencyTaskIds` não são utilizados nessa operação de atualização.

### 8.9. Concluir tarefa

```http
PATCH /api/tasks/{id}/complete
```

Resposta: `200 OK`.

A conclusão verifica se existem dependências pendentes.

Quando a tarefa é concluída, o sistema também pode:

- Registrar a alteração no histórico.
- Cancelar lembretes pendentes.
- Notificar tarefas que deixaram de estar bloqueadas.
- Gerar a próxima ocorrência, caso pertença a uma série recorrente.

### 8.10. Reabrir tarefa

```http
PATCH /api/tasks/{id}/reopen
```

Resposta: `200 OK`.

A tarefa retorna ao status `TODO`.

### 8.11. Cancelar tarefa

```http
PATCH /api/tasks/{id}/cancel
```

Parâmetro opcional:

```text
scope
```

Valores possíveis:

- `THIS_OCCURRENCE`
- `THIS_AND_FUTURE`
- `ENTIRE_SERIES`

Exemplo:

```http
PATCH /api/tasks/10/cancel?scope=THIS_AND_FUTURE
```

Para tarefas recorrentes, o escopo determina quais ocorrências serão canceladas.

Resposta: `200 OK`.

### 8.12. Excluir tarefa

```http
DELETE /api/tasks/{id}
```

Resposta: `204 No Content`.

A exclusão também trata subtarefas, dependências, lembretes e registros históricos conforme as regras implementadas no serviço e no banco de dados.

## 9. Subtarefas

Prefixo:

```text
/api/tasks/{taskId}/subtasks
```

### 9.1. Criar subtarefa

```http
POST /api/tasks/{taskId}/subtasks
```

Corpo:

```json
{
  "title": "Criar filtro JWT",
  "description": "Implementar validação do token"
}
```

Validações:

- Título obrigatório.
- Título com máximo de 150 caracteres.
- Descrição com máximo de 1000 caracteres.

Resposta: `201 Created`.

A subtarefa pertence ao mesmo projeto da tarefa principal e recebe inicialmente o responsável da tarefa principal.

### 9.2. Listar subtarefas

```http
GET /api/tasks/{taskId}/subtasks
```

Suporta paginação.

Resposta: `200 OK`.

### 9.3. Atualizar subtarefa

```http
PUT /api/tasks/{taskId}/subtasks/{subtaskId}
```

Corpo:

```json
{
  "title": "Criar filtro JWT",
  "description": "Validar assinatura e expiração",
  "status": "IN_PROGRESS",
  "priority": "HIGH",
  "dueDate": "2026-12-20",
  "assigneeId": 2
}
```

Resposta: `200 OK`.

A atualização permite alterar título, descrição, status, prioridade, vencimento e responsável.

O status da tarefa principal pode ser sincronizado com o estado das subtarefas.

Atualmente, não existe endpoint específico para excluir uma subtarefa individualmente.

## 10. Comentários de tarefas

Prefixo:

```text
/api/tasks/{taskId}/comments
```

### 10.1. Criar comentário

```http
POST /api/tasks/{taskId}/comments
```

Corpo:

```json
{
  "content": "A implementação foi iniciada."
}
```

Validações:

- Conteúdo obrigatório.
- Máximo de 5000 caracteres.

Resposta: `201 Created`.

### 10.2. Listar comentários

```http
GET /api/tasks/{taskId}/comments
```

Parâmetros:

| Parâmetro | Padrão | Descrição |
|---|---|---|
| page | 0 | Página |
| size | 10 | Quantidade por página |
| sortBy | createdAt | Campo de ordenação |
| direction | desc | Direção |

Campos permitidos:

- `createdAt`
- `updatedAt`
- `content`

Resposta: `200 OK`.

### 10.3. Atualizar comentário

```http
PUT /api/tasks/{taskId}/comments/{commentId}
```

Corpo:

```json
{
  "content": "Comentário atualizado."
}
```

Resposta: `200 OK`.

### 10.4. Excluir comentário

```http
DELETE /api/tasks/{taskId}/comments/{commentId}
```

Resposta: `204 No Content`.

As operações são limitadas aos comentários da tarefa e seguem as regras de autorização do serviço.

## 11. Histórico de tarefas

O sistema disponibiliza históricos individuais e históricos gerais por projeto.

### 11.1. Histórico de uma tarefa

```http
GET /api/tasks/{taskId}/history
```

Parâmetros:

| Parâmetro | Padrão | Descrição |
|---|---|---|
| page | 0 | Página |
| size | 10 | Quantidade por página |
| sortBy | createdAt | Campo de ordenação |
| direction | desc | Direção |

Campos permitidos:

- `createdAt`
- `action`
- `fieldName`

Resposta: `200 OK`.

### 11.2. Histórico de um projeto

```http
GET /api/projects/{projectId}/history
```

Utiliza os mesmos parâmetros de paginação e ordenação do histórico individual.

Resposta: `200 OK`.

Os registros podem conter:

- Usuário responsável pela alteração.
- Ação executada.
- Campo alterado.
- Valor anterior.
- Novo valor.
- Data de criação do registro.

## 12. Dependências entre tarefas

Prefixo:

```text
/api/projects/{projectId}/tasks/{taskId}/dependencies
```

Uma dependência representa uma tarefa que precisa ser concluída antes que outra possa avançar.

### 12.1. Adicionar dependência

```http
POST /api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}
```

Exemplo:

```http
POST /api/projects/1/tasks/10/dependencies/5
```

Nesse exemplo, a tarefa 10 depende da tarefa 5.

Resposta: `201 Created`.

Regras:

- As tarefas precisam pertencer ao mesmo projeto.
- O usuário precisa ter acesso ao projeto.
- Não são permitidas dependências duplicadas.
- Não são permitidas dependências da tarefa para ela mesma.
- O serviço impede ciclos transitivos.
- Uma tarefa concluída só pode receber dependências que também estejam concluídas.

### 12.2. Remover dependência

```http
DELETE /api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}
```

Resposta: `204 No Content`.

Se a remoção desbloquear uma tarefa atribuída a um usuário, o sistema poderá gerar uma notificação.

### 12.3. Listar dependências

```http
GET /api/projects/{projectId}/tasks/{taskId}/dependencies
```

Suporta paginação.

Resposta: `200 OK`.

Retorna as tarefas das quais a tarefa atual depende.

### 12.4. Listar tarefas dependentes

```http
GET /api/projects/{projectId}/tasks/{taskId}/dependencies/dependents
```

Suporta paginação.

Resposta: `200 OK`.

Retorna as tarefas que dependem da tarefa atual.

### 12.5. Consultar situação das dependências

```http
GET /api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status
```

Resposta: `200 OK`.

Exemplo:

```json
{
  "taskId": 10,
  "blocked": true,
  "totalDependencies": 3,
  "pendingDependencies": 2
}
```

Uma dependência é considerada pendente enquanto a tarefa pré-requisito não estiver com status `DONE`. Portanto, tarefas canceladas também são consideradas pendências pela implementação atual.

## 13. Notificações

Prefixo:

```text
/api/notifications
```

As notificações são associadas ao usuário autenticado.

### 13.1. Listar notificações

```http
GET /api/notifications
```

Parâmetros:

| Parâmetro | Padrão | Descrição |
|---|---|---|
| filter | ALL | Filtro de leitura |
| page | 0 | Página |
| size | 10 | Quantidade por página |

Filtros disponíveis:

- `ALL`
- `UNREAD`
- `READ`

Exemplo:

```http
GET /api/notifications?filter=UNREAD&page=0&size=10
```

Resposta: `200 OK`.

### 13.2. Marcar notificação como lida

```http
PATCH /api/notifications/{id}/read
```

Resposta: `200 OK`.

### 13.3. Marcar todas como lidas

```http
PATCH /api/notifications/read-all
```

Resposta: `200 OK`.

O corpo da resposta contém a quantidade de notificações atualizadas.

### 13.4. Contar notificações não lidas

```http
GET /api/notifications/unread/count
```

Resposta: `200 OK`.

Retorna um número inteiro.

### 13.5. Excluir notificação

```http
DELETE /api/notifications/{id}
```

Resposta: `204 No Content`.

### 13.6. Excluir todas as notificações

```http
DELETE /api/notifications
```

Resposta: `200 OK`.

Retorna a quantidade de notificações excluídas.

## 14. Saúde da aplicação

A aplicação disponibiliza um endpoint simples para verificar se o servidor está respondendo.

```http
GET /api/health
```

Essa rota não exige autenticação.

Resposta: `200 OK`.

```json
{
  "status": "UP",
  "application": "Fluxora"
}
```

## 15. Paginação

Diversos endpoints utilizam a paginação do Spring Data.

Os parâmetros mais comuns são:

| Parâmetro | Descrição |
|---|---|
| page | Número da página, começando em zero |
| size | Quantidade de registros por página |
| sort | Campo e direção da ordenação, quando suportado |

Exemplo:

```http
GET /api/projects?page=0&size=10&sort=createdAt,desc
```

As respostas paginadas utilizam a estrutura `Page` do Spring Data.

Exemplo simplificado:

```json
{
  "content": [],
  "totalElements": 25,
  "totalPages": 3,
  "size": 10,
  "number": 0,
  "first": true,
  "last": false,
  "empty": false
}
```

Os campos adicionais da resposta podem variar conforme a versão e a configuração do Spring Data.

Nem todos os endpoints paginados possuem os mesmos parâmetros de ordenação. Os endpoints que recebem `Pageable` diretamente utilizam a configuração padrão do Spring Data, enquanto alguns controllers definem campos permitidos explicitamente.

## 16. Códigos HTTP

Os principais códigos utilizados pela API são:

| Código | Significado | Situação |
|---|---|---|
| 200 | OK | Consulta ou atualização concluída |
| 201 | Created | Recurso criado |
| 204 | No Content | Exclusão ou operação sem corpo de resposta |
| 400 | Bad Request | Dados inválidos ou regra de negócio violada |
| 401 | Unauthorized | Usuário não autenticado ou credenciais inválidas |
| 403 | Forbidden | Usuário autenticado sem permissão |
| 404 | Not Found | Recurso não encontrado ou não acessível |
| 409 | Conflict | Conflito com o estado atual ou duplicidade |

A aplicação também utiliza `GlobalExceptionHandler` para tratar exceções de negócio.

Entre os tratamentos identificados estão:

- `TaskNotFoundException`: 404.
- `EmailAlreadyRegisteredException`: 409.
- `BadCredentialsException`: 401.
- `IllegalArgumentException`: 400.
- `IllegalStateException`: 400.

A validação dos DTOs utiliza Jakarta Bean Validation e a anotação `@Valid`.

O tratamento específico das exceções de validação deve ser conferido no `GlobalExceptionHandler`; não se deve presumir um formato padronizado de erro sem verificar sua implementação.

## 17. Recursos internos sem endpoints REST

Nem todos os serviços da aplicação possuem endpoints HTTP correspondentes.

Um exemplo importante é o gerenciamento de lembretes.

Existem implementações para:

- Configurar lembretes de tarefas.
- Consultar configurações de lembretes.
- Reprogramar lembretes.
- Cancelar lembretes pendentes.
- Processar lembretes vencidos automaticamente.

Entretanto, os controllers atuais não expõem endpoints para configurar ou consultar lembretes.

O processamento ocorre internamente por meio de `TaskReminderScheduler`, que utiliza agendamento do Spring.

Portanto, não existem atualmente rotas REST públicas para operações como:

```text
POST /api/tasks/{id}/reminders
GET  /api/tasks/{id}/reminders
```

Esses caminhos seriam possíveis decisões de implementação futura, não endpoints disponíveis na API atual.

## 18. Observações sobre os contratos atuais

Durante a análise dos controllers e DTOs, foram identificados alguns pontos que merecem atenção.

### 18.1. Campos `creatAt`

Os DTOs `UserResponse` e `ProjectResponse` utilizam a propriedade:

```text
creatAt
```

Embora o significado seja a data de criação, o nome está escrito dessa maneira no contrato JSON atual.

Uma correção futura para `createdAt` exigiria atualizar os DTOs e considerar a compatibilidade com clientes existentes.

### 18.2. Histórico de tarefas

O método `TaskHistoryResponse.from()` utiliza atualmente:

```java
history.getTask() != null ? history.getId() : null
```

para preencher `taskId`.

Isso significa que, quando existe uma tarefa associada, o campo `taskId` recebe o ID do próprio registro de histórico, em vez do ID da tarefa.

O comportamento esperado provavelmente seria utilizar o ID da tarefa associada.

Esse ponto deve ser corrigido e coberto por testes.

### 18.3. Prioridade URGENT

O enum da aplicação possui a prioridade `URGENT`, mas a restrição de valores da coluna correspondente no banco de dados precisa ser compatível com esse valor.

É importante conferir essa compatibilidade antes de documentar `URGENT` como um valor aceito em todos os ambientes.

### 18.4. Cancelamento de recorrência

O cancelamento de uma tarefa recorrente utiliza o parâmetro de consulta `scope`.

Embora exista um DTO chamado `RecurrenceCancellationRequest`, o controller atual não recebe esse DTO no corpo da requisição.

O contrato efetivamente utilizado é:

```http
PATCH /api/tasks/{id}/cancel?scope=THIS_OCCURRENCE
```

### 18.5. Atualização de membros

O endpoint de alteração de papel utiliza `ProjectMemberRequest`, que exige e-mail e papel.

Entretanto, o serviço utiliza somente o papel informado. Um DTO específico para alteração de papel poderia tornar esse contrato mais claro.

## 19. Resumo dos endpoints

| Recurso | Método | Endpoint |
|---|---|---|
| Autenticação | POST | `/api/auth/register` |
| Autenticação | POST | `/api/auth/login` |
| Saúde | GET | `/api/health` |
| Projetos | POST | `/api/projects` |
| Projetos | GET | `/api/projects` |
| Projetos | GET | `/api/projects/{id}` |
| Projetos | PATCH | `/api/projects/{id}` |
| Projetos | DELETE | `/api/projects/{id}` |
| Membros | POST | `/api/projects/{projectId}/members` |
| Membros | GET | `/api/projects/{projectId}/members` |
| Membros | PATCH | `/api/projects/{projectId}/members/{memberId}` |
| Membros | DELETE | `/api/projects/{projectId}/members/{memberId}` |
| Categorias | POST | `/api/categories` |
| Categorias | GET | `/api/categories` |
| Categorias | GET | `/api/categories/{id}` |
| Categorias | PUT | `/api/categories/{id}` |
| Categorias | DELETE | `/api/categories/{id}` |
| Tarefas | POST | `/api/projects/{projectId}/tasks` |
| Tarefas | GET | `/api/projects/{projectId}/tasks` |
| Tarefas | GET | `/api/tasks/{id}` |
| Tarefas | GET | `/api/tasks/overdue` |
| Tarefas | GET | `/api/tasks/due-today` |
| Tarefas | GET | `/api/tasks/upcoming` |
| Tarefas | GET | `/api/tasks/statistics` |
| Tarefas | PUT | `/api/tasks/{id}` |
| Tarefas | PATCH | `/api/tasks/{id}/recurrence` |
| Tarefas | PATCH | `/api/tasks/{id}/complete` |
| Tarefas | PATCH | `/api/tasks/{id}/reopen` |
| Tarefas | PATCH | `/api/tasks/{id}/cancel` |
| Tarefas | DELETE | `/api/tasks/{id}` |
| Categorias de tarefas | PUT | `/api/tasks/{tasksId}/categories/{categoryId}` |
| Categorias de tarefas | DELETE | `/api/tasks/{tasksId}/categories/{categoryId}` |
| Subtarefas | POST | `/api/tasks/{taskId}/subtasks` |
| Subtarefas | GET | `/api/tasks/{taskId}/subtasks` |
| Subtarefas | PUT | `/api/tasks/{taskId}/subtasks/{subtaskId}` |
| Comentários | GET | `/api/tasks/{taskId}/comments` |
| Comentários | POST | `/api/tasks/{taskId}/comments` |
| Comentários | PUT | `/api/tasks/{taskId}/comments/{commentId}` |
| Comentários | DELETE | `/api/tasks/{taskId}/comments/{commentId}` |
| Histórico | GET | `/api/tasks/{taskId}/history` |
| Histórico | GET | `/api/projects/{projectId}/history` |
| Dependências | POST | `/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}` |
| Dependências | DELETE | `/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}` |
| Dependências | GET | `/api/projects/{projectId}/tasks/{taskId}/dependencies` |
| Dependências | GET | `/api/projects/{projectId}/tasks/{taskId}/dependencies/dependents` |
| Dependências | GET | `/api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status` |
| Notificações | GET | `/api/notifications` |
| Notificações | PATCH | `/api/notifications/{id}/read` |
| Notificações | PATCH | `/api/notifications/read-all` |
| Notificações | GET | `/api/notifications/unread/count` |
| Notificações | DELETE | `/api/notifications/{id}` |
| Notificações | DELETE | `/api/notifications` |

## 20. Considerações finais

A API REST do Fluxora organiza suas funcionalidades em recursos independentes, mantendo a comunicação entre clientes e aplicação por meio de endpoints HTTP.

A autenticação JWT protege as operações privadas, enquanto os serviços concentram as regras de negócio e verificações de acesso.

A API contempla:

- Gerenciamento de usuários e autenticação.
- Projetos e membros.
- Categorias.
- Tarefas e subtarefas.
- Comentários e históricos.
- Recorrência.
- Dependências entre tarefas.
- Notificações.
- Consultas e estatísticas.

A documentação dos contratos deve acompanhar a evolução dos controllers e DTOs para garantir que os clientes da aplicação utilizem os endpoints e formatos realmente implementados.