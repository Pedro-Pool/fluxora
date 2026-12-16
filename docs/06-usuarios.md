# Usuários

## 1. Visão geral

O módulo de usuários é responsável pelo cadastro e pela persistência das contas utilizadas no Fluxora.

Cada usuário possui informações básicas de identificação, credenciais de autenticação e uma configuração de fuso horário.

O usuário também representa a identidade utilizada pelo sistema para controlar o acesso aos projetos e às tarefas.

As principais responsabilidades do módulo são:

- Cadastrar novos usuários.
- Validar os dados recebidos no cadastro.
- Normalizar endereços de e-mail.
- Verificar se um e-mail já está registrado.
- Armazenar senhas de forma segura.
- Persistir os dados no PostgreSQL.
- Disponibilizar os dados públicos do usuário por meio de DTOs.
- Fornecer suporte à identificação dos usuários durante a autenticação.

## 2. Estrutura do módulo

As principais classes envolvidas são:

| Pacote | Classe | Responsabilidade |
|---|---|---|
| `controller` | `UserController` | Receber requisições de cadastro e login |
| `service` | `UserService` | Executar a lógica de cadastro |
| `service` | `AuthService` | Validar credenciais e realizar login |
| `entity` | `User` | Representar o usuário no banco de dados |
| `repository` | `UserRepository` | Consultar e persistir usuários |
| `dto.request` | `UserRegistrationRequest` | Validar os dados de cadastro |
| `dto.request` | `LoginRequest` | Validar os dados de login |
| `dto.response` | `UserResponse` | Representar os dados retornados no cadastro |
| `dto.response` | `LoginResponse` | Representar a resposta de autenticação |

## 3. Entidade User

A entidade está localizada em:

`entity/User.java`

Ela representa a tabela `users` do PostgreSQL.

### 3.1. Atributos

| Atributo | Tipo | Descrição |
|---|---|---|
| `id` | `Long` | Identificador único |
| `name` | `String` | Nome do usuário |
| `email` | `String` | Endereço de e-mail |
| `passwordHash` | `String` | Hash da senha |
| `createAt` | `LocalDateTime` | Data e hora de criação |
| `timezone` | `String` | Fuso horário do usuário |

### 3.2. Mapeamento JPA

A entidade utiliza:

- `@Entity` para indicar que representa uma entidade persistente.
- `@Table(name = "users")` para definir a tabela.
- `@Id` para identificar a chave primária.
- `@GeneratedValue(strategy = GenerationType.IDENTITY)` para geração automática do identificador.
- `@Column` para configurar as propriedades das colunas.

O campo `passwordHash` é mapeado para a coluna `password_hash`.

### 3.3. Validações da entidade

O construtor principal aplica validações adicionais:

**Nome**
- Não pode ser nulo.
- Não pode estar vazio ou conter somente espaços.
- Deve possuir no máximo 100 caracteres.

**E-mail**
- Não pode ser nulo.
- Não pode estar vazio.
- Deve possuir no máximo 254 caracteres.

**Hash da senha**
- Não pode ser nulo.
- Não pode estar vazio.
- Deve possuir no máximo 60 caracteres.

Após as validações, nome e e-mail são normalizados com `trim()`.

O e-mail também é convertido para letras minúsculas utilizando `Locale.ROOT`.

### 3.4. Data de criação

A entidade utiliza `@PrePersist` para preencher automaticamente o campo `createAt`.

O método `onCreate()` atribui:

`LocalDateTime.now()`

Dessa forma, a data de criação é registrada quando o usuário é persistido pela primeira vez.

### 3.5. Fuso horário

O usuário possui um atributo `timezone`, cujo valor inicial é:

`America/Sao_Paulo`

O método `updateTimezone()` permite alterar essa configuração.

Antes de atualizar o valor, o método verifica:

1. Se o fuso horário foi informado.
2. Se o valor não está vazio.
3. Se o identificador corresponde a um fuso horário reconhecido pela API `ZoneId`.

Caso o valor seja inválido, é lançada `IllegalArgumentException`.

**Observação:** embora a entidade disponibilize essa funcionalidade, o `UserController` analisado ainda não possui um endpoint para atualização do fuso horário.

## 4. DTO de cadastro

O DTO está localizado em:

`dto/request/UserRegistrationRequest.java`

Ele utiliza Bean Validation para validar os dados recebidos pela API.

### 4.1. Campos e regras

| Campo | Validação |
|---|---|
| `name` | Obrigatório e máximo de 100 caracteres |
| `email` | Obrigatório, formato de e-mail válido e máximo de 254 caracteres |
| `password` | Obrigatória, mínimo de 8 e máximo de 72 caracteres |

As anotações utilizadas são:

- `@NotBlank`: impede valores nulos, vazios ou contendo somente espaços.
- `@Email`: verifica o formato do endereço de e-mail.
- `@Size`: define limites de tamanho.

O controller utiliza `@Valid` para executar essas validações antes de chamar o serviço.

## 5. Cadastro de usuários

O cadastro é disponibilizado pelo endpoint:

`POST /api/auth/register`

A implementação está no método `register()` de `UserController`.

### 5.1. Exemplo de requisição

```json
{
  "name": "João Silva",
  "email": "joao@email.com",
  "password": "senha123"
}
```

### 5.2. Fluxo de execução

O processo acontece da seguinte maneira:

1. O cliente envia os dados de cadastro.
2. O Spring valida o DTO `UserRegistrationRequest`.
3. O `UserController` recebe os dados.
4. O controller chama `UserService.register()`.
5. O serviço normaliza o endereço de e-mail.
6. O serviço verifica se o e-mail já existe.
7. A senha é codificada utilizando `PasswordEncoder`.
8. Uma nova entidade `User` é criada.
9. O usuário é persistido por `UserRepository`.
10. O resultado é convertido para `UserResponse`.
11. A API retorna HTTP `201 Created`.

### 5.3. Normalização do e-mail

O serviço executa:

```java
String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
```

Isso evita tratar endereços com diferenças de espaços ou letras maiúsculas como identificadores diferentes.

Por exemplo:

` JOAO@EMAIL.COM `

É normalizado para:

`joao@email.com`

### 5.4. Verificação de duplicidade

Antes de cadastrar o usuário, o serviço executa:

```java
userRepository.existsByEmail(normalizedEmail);
```

Se o endereço já estiver registrado, é lançada:

`EmailAlreadyRegisteredException`

O `GlobalExceptionHandler` transforma essa exceção em HTTP `409 Conflict`.

### 5.5. Proteção da senha

A senha recebida nunca é armazenada diretamente.

O serviço utiliza:

```java
String passwordHash = passwordEncoder.encode(password);
```

O resultado é armazenado no atributo `passwordHash`.

A implementação de `PasswordEncoder` é configurada no `SecurityConfig` utilizando `BCryptPasswordEncoder`.

O hash gerado é persistido na coluna `password_hash`.

## 6. Controller de usuários

A implementação está em:

`controller/UserController.java`

O controller possui a seguinte configuração:

```java
@RestController
@RequestMapping("/api/auth")
```

Ele disponibiliza dois endpoints.

### 6.1. Cadastro

| Propriedade | Valor |
|---|---|
| Método HTTP | POST |
| Endpoint | `/api/auth/register` |
| Autenticação | Pública |
| Corpo | `UserRegistrationRequest` |
| Resposta | `UserResponse` |
| Status de sucesso | 201 Created |

### 6.2. Login

| Propriedade | Valor |
|---|---|
| Método HTTP | POST |
| Endpoint | `/api/auth/login` |
| Autenticação | Pública |
| Corpo | `LoginRequest` |
| Resposta | `LoginResponse` |
| Status de sucesso | 200 OK |

O login é delegado ao `AuthService`, responsável pela validação das credenciais e geração do JWT.

Os detalhes desse processo estão documentados em `05-autenticacao-autorizacao.md`.

## 7. Repository de usuários

A implementação está em:

`repository/UserRepository.java`

O repositório estende:

```java
JpaRepository<User, Long>
```

Isso disponibiliza operações padrão de persistência, incluindo:

- Salvar usuários.
- Buscar por identificador.
- Consultar todos os registros.
- Excluir registros.
- Verificar existência de registros.

Além disso, existem dois métodos específicos.

### 7.1. findByEmail

```java
Optional<User> findByEmail(String email);
```

Busca um usuário pelo endereço de e-mail.

O retorno é um `Optional<User>`, permitindo representar a ausência de um usuário encontrado.

Esse método é utilizado durante o processo de autenticação.

### 7.2. existsByEmail

```java
boolean existsByEmail(String email);
```

Verifica se já existe um usuário cadastrado com determinado endereço de e-mail.

É utilizado pelo `UserService` para impedir cadastros duplicados.

## 8. DTO de resposta

A implementação está em:

`dto/response/UserResponse.java`

O DTO é um record que contém:

| Campo | Tipo | Descrição |
|---|---|---|
| `id` | `Long` | Identificador do usuário |
| `name` | `String` | Nome |
| `email` | `String` | E-mail |
| `creatAt` | `LocalDateTime` | Data de criação |

O método estático `from(User user)` converte a entidade para o DTO.

Essa conversão permite retornar informações do usuário sem expor diretamente a entidade JPA.

**Importante:** o DTO não inclui `passwordHash`, evitando expor informações relacionadas às credenciais.

## 9. Relacionamento com projetos

Os usuários participam dos projetos por meio da entidade:

`ProjectMember`

Essa entidade representa o relacionamento entre `User` e `Project`.

Um usuário pode participar de vários projetos, e um projeto pode possuir vários usuários.

O relacionamento também armazena o papel do usuário no projeto:

- OWNER;
- ADMIN;
- MEMBER.

O gerenciamento dessas participações é realizado pelo módulo de membros de projetos, documentado em `07-projetos.md`.

## 10. Transações

O `UserService` utiliza:

```java
@Transactional(readOnly = true)
```

Essa configuração define as operações da classe como somente leitura por padrão.

O método `register()` utiliza:

```java
@Transactional
```

Assim, o cadastro é executado dentro de uma transação de escrita.

Caso ocorra uma falha durante a operação, a transação pode ser revertida, evitando a persistência parcial do cadastro.

## 11. Limitações atuais do módulo

Com base nos arquivos analisados, o módulo possui algumas funcionalidades que ainda não estão disponíveis pela API:

- Consulta de usuários por identificador.
- Listagem de usuários.
- Atualização do nome.
- Atualização do e-mail.
- Alteração de senha.
- Exclusão de conta.
- Endpoint para atualização do fuso horário.

A entidade já possui suporte à atualização do fuso horário, mas essa operação ainda não está exposta pelo controller analisado.

Esses pontos podem ser considerados em futuras evoluções do sistema.

## 12. Resumo

O módulo de usuários é responsável por criar e persistir as contas utilizadas pelo Fluxora.

O cadastro possui validações com Bean Validation, normalização de e-mail, verificação de duplicidade e proteção de senhas utilizando BCrypt.

A entidade `User` mantém os dados principais da conta, enquanto o `UserRepository` fornece os mecanismos de persistência e consulta.

A autenticação é delegada ao `AuthService`, e a participação dos usuários nos projetos é controlada por meio de `ProjectMember`.

A estrutura atual mantém separadas as responsabilidades de controller, serviço, entidade, repositório e DTO, facilitando a manutenção e a evolução do módulo.