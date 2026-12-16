# Projetos

## 1. Visão geral

O módulo de projetos é responsável por organizar o trabalho dentro do Fluxora.

Um projeto funciona como um espaço compartilhado no qual os usuários podem criar e gerenciar tarefas, organizar membros e acompanhar atividades.

Cada projeto possui um proprietário e pode ter outros usuários associados, com diferentes níveis de permissão.

As principais funcionalidades são:

- Criar projetos.
- Consultar projetos dos quais o usuário participa.
- Atualizar informações dos projetos.
- Excluir projetos.
- Adicionar membros.
- Listar membros.
- Alterar papéis dos membros.
- Remover membros.
- Controlar permissões por meio dos papéis OWNER, ADMIN e MEMBER.

## 2. Estrutura do módulo

As principais classes envolvidas são:

| Pacote | Classe | Responsabilidade |
|---|---|---|
| `controller` | `ProjectController` | Disponibilizar operações de projetos |
| `controller` | `ProjectMemberController` | Disponibilizar operações de membros |
| `service` | `ProjectService` | Implementar regras de negócio dos projetos |
| `service` | `ProjectMemberService` | Implementar regras de gerenciamento de membros |
| `entity` | `Project` | Representar um projeto |
| `entity` | `ProjectMember` | Representar a participação de um usuário |
| `repository` | `ProjectRepository` | Consultar e persistir projetos |
| `repository` | `ProjectMemberRepository` | Consultar e persistir participações |
| `enums` | `ProjectRole` | Definir os papéis dos membros |
| `validation.project` | `ProjectPermissionValidator` | Definir as validações de permissão |
| `validation.project` | `ProjectPermissionValidatorImpl` | Implementar as regras de autorização |
| `dto.request` | `ProjectRequest` | Validar dados de projetos |
| `dto.request` | `ProjectMemberRequest` | Validar dados de membros |
| `dto.response` | `ProjectResponse` | Representar a resposta de projetos |
| `dto.response` | `ProjectMemberResponse` | Representar a resposta de membros |

## 3. Entidade Project

A entidade está localizada em:

`entity/Project.java`

Ela representa a tabela `projects` do banco de dados.

### 3.1. Atributos

| Atributo | Tipo | Descrição |
|---|---|---|
| `id` | `Long` | Identificador único |
| `name` | `String` | Nome do projeto |
| `description` | `String` | Descrição do projeto |
| `user` | `User` | Usuário responsável pela criação |
| `members` | `List<ProjectMember>` | Participantes do projeto |
| `createdAt` | `LocalDateTime` | Data de criação |

### 3.2. Relacionamento com User

A entidade possui:

`@ManyToOne(fetch = FetchType.LAZY, optional = false)`

Esse relacionamento utiliza a coluna `user_id`.

Ele representa o usuário associado à criação do projeto.

É importante observar que esse relacionamento é diferente da participação dos usuários em projetos.

O campo `user` identifica o usuário responsável pela criação, enquanto `members` representa os participantes e seus respectivos papéis.

### 3.3. Relacionamento com ProjectMember

A entidade utiliza:

`@OneToMany(mappedBy = "project", fetch = FetchType.LAZY)`

Um projeto pode possuir vários registros em `project_members`.

A lista `members` é utilizada para representar essas participações.

O método `addMember()` adiciona um participante à coleção e associa o membro ao projeto.

### 3.4. Validação do nome

O nome é obrigatório e deve possuir no máximo 100 caracteres.

A validação é realizada pelo método `validateName()`.

Esse método:

1. Verifica se o nome é nulo.
2. Verifica se está vazio ou contém somente espaços.
3. Remove espaços extras nas extremidades.
4. Verifica o limite de caracteres.

Caso alguma regra seja violada, é lançada `IllegalArgumentException`.

### 3.5. Descrição

A descrição é opcional.

Seu tamanho máximo é de 1000 caracteres, conforme o DTO `ProjectRequest` e o mapeamento da entidade.

### 3.6. Data de criação

O campo `createdAt` é preenchido automaticamente pelo método `onCreate()`, utilizando `@PrePersist`.

A data é registrada quando o projeto é persistido pela primeira vez.

## 4. Entidade ProjectMember

A implementação está em:

`entity/ProjectMember.java`

Essa entidade representa a participação de um usuário em determinado projeto.

Ela é responsável por armazenar a associação entre projeto, usuário e papel.

### 4.1. Atributos

| Atributo | Tipo | Descrição |
|---|---|---|
| `id` | `Long` | Identificador da participação |
| `project` | `Project` | Projeto relacionado |
| `user` | `User` | Usuário participante |
| `role` | `ProjectRole` | Papel do usuário |
| `joinedAt` | `LocalDateTime` | Data de entrada no projeto |

### 4.2. Relacionamentos

A entidade possui dois relacionamentos `ManyToOne`:

- `ProjectMember -> Project`
- `ProjectMember -> User`

Ambos utilizam carregamento `LAZY` e são obrigatórios.

Isso permite que cada participação esteja associada a exatamente um projeto e um usuário.

### 4.3. Data de entrada

O campo `joinedAt` é preenchido pelo método `onCreate()`, utilizando `@PrePersist`.

Assim, a data de entrada é registrada automaticamente quando a participação é criada.

### 4.4. Alteração de papel

O método `changeRole()` permite atualizar o papel do membro.

O método impede que um valor nulo seja atribuído.

As restrições sobre quem pode alterar papéis são aplicadas pelo `ProjectMemberService` e pelo `ProjectPermissionValidator`.

## 5. Papéis dos membros

Os papéis são definidos pelo enum:

`enums/ProjectRole.java`

Existem três níveis de participação.

### 5.1. OWNER

O OWNER é o proprietário do projeto.

Possui as permissões mais amplas:

- Consultar o projeto.
- Atualizar o projeto.
- Excluir o projeto.
- Adicionar membros.
- Listar membros.
- Alterar papéis dos membros.
- Remover membros.

O proprietário não pode ser removido pelas operações disponíveis de gerenciamento de membros.

### 5.2. ADMIN

O ADMIN possui permissões administrativas limitadas.

Pode:

- Consultar o projeto.
- Atualizar o projeto.
- Adicionar membros com papel MEMBER.
- Listar membros.

Não pode:

- Excluir o projeto.
- Remover membros.
- Alterar papéis dos membros.
- Adicionar outros administradores.
- Adicionar outro proprietário.

### 5.3. MEMBER

O MEMBER possui permissões de participação.

Pode:

- Consultar o projeto.
- Listar os membros.
- Acessar as funcionalidades permitidas aos participantes, incluindo o gerenciamento de tarefas conforme as regras do módulo correspondente.

Não pode:

- Atualizar os dados do projeto.
- Excluir o projeto.
- Adicionar membros.
- Alterar papéis.
- Remover membros.

### 5.4. Matriz de permissões

| Operação | OWNER | ADMIN | MEMBER |
|---|:---:|:---:|:---:|
| Consultar projeto | Sim | Sim | Sim |
| Atualizar projeto | Sim | Sim | Não |
| Excluir projeto | Sim | Não | Não |
| Listar membros | Sim | Sim | Sim |
| Adicionar MEMBER | Sim | Sim | Não |
| Adicionar ADMIN | Sim | Não | Não |
| Adicionar OWNER | Não | Não | Não |
| Alterar papel de membro | Sim | Não | Não |
| Remover membro | Sim | Não | Não |

A criação de um novo OWNER por meio das operações de gerenciamento de membros não é permitida.

## 6. Criação de projetos

O endpoint de criação é:

`POST /api/projects`

A implementação está no método `create()` de `ProjectController`.

### 6.1. Exemplo de requisição

```json
{
  "name": "Fluxora Backend",
  "description": "Desenvolvimento da API e das funcionalidades do sistema."
}
```

### 6.2. Validação

O DTO `ProjectRequest` aplica as seguintes regras:

| Campo | Validação |
|---|---|
| `name` | Obrigatório e máximo de 100 caracteres |
| `description` | Opcional e máximo de 1000 caracteres |

O controller utiliza `@Valid` para executar as validações.

### 6.3. Fluxo de criação

O `ProjectService.create()` executa:

1. Busca o usuário autenticado pelo e-mail.
2. Cria uma nova entidade `Project`.
3. Associa o usuário ao projeto por meio de `assignTo()`.
4. Persiste o projeto.
5. Cria uma participação em `ProjectMember`.
6. Define o papel inicial como `OWNER`.
7. Associa a participação ao projeto.
8. Persiste a participação.
9. Retorna o projeto criado.

Dessa forma, todo projeto criado possui automaticamente um proprietário.

### 6.4. Resposta

O endpoint retorna HTTP `201 Created`.

A resposta utiliza o DTO `ProjectResponse`.

## 7. Consulta de projetos

### 7.1. Listagem

Endpoint:

`GET /api/projects`

O método `findAll()` recebe o usuário autenticado e um objeto `Pageable`.

A consulta é executada por:

`findDistinctByMembers_User_Id(userId, pageable)`

Isso significa que o usuário recebe somente os projetos dos quais participa.

O resultado é retornado como uma página de `ProjectResponse`.

A paginação e a ordenação seguem os recursos disponibilizados pelo Spring Data.

### 7.2. Consulta por identificador

Endpoint:

`GET /api/projects/{id}`

O método `findById()` verifica se o projeto pertence ao conjunto de projetos dos quais o usuário participa.

A consulta utiliza:

`findByIdAndMembers_User_Id(id, userId)`

Caso não exista uma participação correspondente, é retornado HTTP `404 Not Found`.

## 8. Atualização de projetos

Endpoint:

`PATCH /api/projects/{id}`

O método `update()` recebe:

- Identificador do projeto.
- Nome atualizado.
- Descrição atualizada.
- E-mail do usuário autenticado.

### 8.1. Regras de autorização

Antes de atualizar o projeto, o serviço:

1. Identifica o usuário.
2. Busca o projeto verificando sua participação.
3. Recupera o registro de `ProjectMember`.
4. Executa `validateCanUpdateProject()`.
5. Atualiza nome e descrição.

Somente OWNER e ADMIN podem executar essa operação.

### 8.2. Atualização dos dados

A entidade utiliza o método:

`updateDetails(name, description)`

O nome passa novamente pelas validações da entidade.

A descrição é atualizada conforme o valor recebido.

O endpoint retorna HTTP `200 OK`.

## 9. Exclusão de projetos

Endpoint:

`DELETE /api/projects/{id}`

Somente o OWNER pode excluir um projeto.

### 9.1. Fluxo de exclusão

O `ProjectService.delete()` executa:

1. Identifica o usuário autenticado.
2. Busca o projeto verificando sua participação.
3. Recupera a participação do usuário.
4. Executa `validateCanDeleteProject()`.
5. Remove os registros de participação do projeto.
6. Exclui o projeto.

A remoção das participações é realizada explicitamente por `deleteAll()` antes da exclusão do projeto.

O endpoint retorna HTTP `204 No Content`.

A exclusão de um projeto também depende das restrições de integridade referencial existentes no banco de dados. Registros históricos associados ao projeto podem impedir a operação caso possuam referências sem exclusão em cascata.

## 10. Gerenciamento de membros

O gerenciamento de membros é realizado pelo:

`ProjectMemberController`

O caminho-base é:

`/api/projects/{projectId}/members`

As operações são implementadas pelo `ProjectMemberService`.

### 10.1. Adicionar membro

Endpoint:

`POST /api/projects/{projectId}/members`

Exemplo:

```json
{
  "email": "maria@email.com",
  "role": "MEMBER"
}
```

O DTO `ProjectMemberRequest` valida:

- E-mail obrigatório.
- Formato de e-mail válido.
- Papel obrigatório.

O serviço executa:

1. Valida a participação de quem está realizando a operação.
2. Verifica se o solicitante pode adicionar membros.
3. Busca o usuário convidado pelo e-mail.
4. Verifica se ele já participa do projeto.
5. Cria a entidade `ProjectMember`.
6. Associa o novo membro ao projeto.
7. Persiste a participação.

Regras adicionais:

- O usuário convidado precisa estar previamente cadastrado.
- Um usuário não pode participar duas vezes do mesmo projeto.
- Não é permitido adicionar outro OWNER.
- ADMIN pode adicionar somente MEMBER.

Respostas importantes:

| Situação | HTTP |
|---|---:|
| Membro adicionado | 201 |
| Usuário convidado não encontrado | 404 |
| Usuário já participa do projeto | 409 |
| Papel inválido | 400 |
| Sem permissão para adicionar o papel solicitado | 403 |

### 10.2. Listar membros

Endpoint:

`GET /api/projects/{projectId}/members`

A operação exige que o solicitante seja participante do projeto.

A consulta utiliza:

`findByProjectId(projectId, pageable)`

O resultado é paginado e convertido para `ProjectMemberResponse`.

O DTO contém:

| Campo | Descrição |
|---|---|
| `id` | Identificador da participação |
| `userId` | Identificador do usuário |
| `name` | Nome do usuário |
| `email` | E-mail do usuário |
| `role` | Papel no projeto |
| `joinedAt` | Data de entrada |

### 10.3. Alterar papel de membro

Endpoint:

`PATCH /api/projects/{projectId}/members/{memberId}`

Exemplo:

```json
{
  "email": "maria@email.com",
  "role": "ADMIN"
}
```

Embora o DTO `ProjectMemberRequest` também exija o campo `email`, o método `changeRole()` utiliza somente o campo `role` para realizar a alteração.

O e-mail não é utilizado para identificar o membro nessa operação.

Regras:

- Somente OWNER pode alterar papéis.
- O papel informado não pode ser nulo.
- Não é permitido atribuir OWNER.
- O papel do OWNER existente não pode ser alterado.
- O membro informado precisa pertencer ao projeto.

A operação retorna HTTP `200 OK`.

### 10.4. Remover membro

Endpoint:

`DELETE /api/projects/{projectId}/members/{memberId}`

Somente OWNER pode remover membros.

O serviço:

1. Valida a participação do solicitante.
2. Verifica se ele é OWNER.
3. Busca o membro pelo identificador e pelo projeto.
4. Verifica se o membro não é OWNER.
5. Remove a participação.

O proprietário não pode ser removido por essa operação.

A resposta de sucesso é HTTP `204 No Content`.

## 11. Validação de permissões

As regras de autorização estão centralizadas em:

`validation/project/ProjectPermissionValidator.java`

A implementação está em:

`validation/project/ProjectPermissionValidatorImpl.java`

A interface define os seguintes métodos:

| Método | Responsabilidade |
|---|---|
| `validateMembership()` | Verificar se o usuário participa do projeto |
| `validateOwner()` | Exigir papel OWNER |
| `validateCanAddMember()` | Validar permissão para adicionar membros |
| `validateCanUpdateProject()` | Validar permissão para atualizar projetos |
| `validateCanDeleteProject()` | Validar permissão para excluir projetos |

### 11.1. Usuário não encontrado

Se o usuário autenticado não existir no banco, a validação retorna HTTP `401 Unauthorized`.

### 11.2. Usuário sem participação

Se o usuário não possuir participação no projeto, é retornado HTTP `404 Not Found`.

A mensagem utilizada é:

`Project not found`

### 11.3. Permissão insuficiente

Quando o usuário está associado ao projeto, mas não possui o papel necessário, é retornado HTTP `403 Forbidden`.

Essa separação permite diferenciar ausência de acesso ao projeto de falta de permissão para determinada operação.

## 12. Repositórios

### 12.1. ProjectRepository

Localização:

`repository/ProjectRepository.java`

Estende:

`JpaRepository<Project, Long>`

Principais métodos:

| Método | Finalidade |
|---|---|
| `findAllByUserId()` | Buscar projetos pelo usuário associado à criação |
| `findDistinctByMembers_User_Id()` | Listar projetos dos quais o usuário participa |
| `findByIdAndUserId()` | Buscar projeto pelo identificador e usuário criador |
| `findByIdAndMembers_User_Id()` | Buscar projeto verificando participação |
| `findByIdForUpdate()` | Buscar projeto utilizando bloqueio pessimista de escrita |

O método `findByIdForUpdate()` utiliza `@Lock(LockModeType.PESSIMISTIC_WRITE)`.

Ele permite bloquear o registro durante uma transação de escrita, evitando determinadas operações concorrentes sobre o mesmo projeto.

### 12.2. ProjectMemberRepository

Localização:

`repository/ProjectMemberRepository.java`

Estende:

`JpaRepository<ProjectMember, Long>`

Principais métodos:

| Método | Finalidade |
|---|---|
| `findByProjectId()` | Listar membros de um projeto |
| `findByProjectIdAndUserId()` | Buscar participação de determinado usuário |
| `existsByProjectIdAndUserId()` | Verificar se usuário já participa |
| `findByIdAndProjectId()` | Buscar membro dentro de um projeto específico |

O repositório possui versões paginada e não paginada de `findByProjectId()`.

## 13. Relacionamento com o banco de dados

O módulo utiliza principalmente duas tabelas:

### 13.1. projects

Armazena os projetos.

Campos principais:

- `id`
- `name`
- `description`
- `user_id`
- `created_at`

O campo `user_id` referencia o usuário associado à criação do projeto.

### 13.2. project_members

Armazena as participações.

Campos principais:

- `id`
- `project_id`
- `user_id`
- `role`
- `joined_at`

As chaves estrangeiras conectam as participações aos projetos e usuários.

Existe também uma restrição de unicidade para a combinação:

`project_id + user_id`

Isso impede que o mesmo usuário possua mais de uma participação no mesmo projeto.

O papel é armazenado como texto, utilizando `EnumType.STRING`.

Os valores possíveis são:

- OWNER
- ADMIN
- MEMBER

## 14. Transações

Os serviços `ProjectService` e `ProjectMemberService` utilizam:

`@Transactional(readOnly = true)`

As operações de escrita possuem `@Transactional` individualmente.

Isso inclui:

- Criação de projetos.
- Atualização de projetos.
- Exclusão de projetos.
- Adição de membros.
- Alteração de papéis.
- Remoção de membros.

Essa estrutura mantém as operações de leitura e escrita organizadas de acordo com suas responsabilidades.

## 15. Resumo dos endpoints

### Projetos

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/projects` | Criar projeto |
| GET | `/api/projects` | Listar projetos do usuário |
| GET | `/api/projects/{id}` | Consultar projeto |
| PATCH | `/api/projects/{id}` | Atualizar projeto |
| DELETE | `/api/projects/{id}` | Excluir projeto |

### Membros

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/projects/{projectId}/members` | Adicionar membro |
| GET | `/api/projects/{projectId}/members` | Listar membros |
| PATCH | `/api/projects/{projectId}/members/{memberId}` | Alterar papel |
| DELETE | `/api/projects/{projectId}/members/{memberId}` | Remover membro |

Todos esses endpoints exigem autenticação JWT.

## 16. Resumo

O módulo de projetos organiza o trabalho colaborativo no Fluxora.

A entidade `Project` representa o projeto, enquanto `ProjectMember` controla a participação dos usuários e seus respectivos papéis.

A autorização é centralizada no `ProjectPermissionValidator`, que verifica a participação e as permissões de cada operação.

O sistema utiliza três papéis:

- OWNER: proprietário e responsável pelo gerenciamento completo do projeto.
- ADMIN: administrador com permissões intermediárias.
- MEMBER: participante com permissões básicas.

A separação entre projetos e participações permite controlar o acesso de maneira independente e facilita a expansão das funcionalidades colaborativas do Fluxora.