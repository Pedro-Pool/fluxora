# Autenticação e autorização

## 1. Visão geral

O Fluxora utiliza autenticação baseada em **JWT (JSON Web Token)**, integrada ao Spring Security.

A aplicação trabalha com sessões stateless: não mantém uma sessão HTTP no servidor. Após realizar o login, o usuário recebe um token JWT e deve enviá-lo nas requisições protegidas.

A autenticação identifica o usuário que está realizando a requisição. A autorização determina se esse usuário pode executar determinada operação, considerando principalmente sua participação e seu papel nos projetos.

O fluxo envolve:

- Spring Security;
- JWT;
- `JwtAuthenticationFilter`;
- `JwtService`;
- `AuthService`;
- `UserService`;
- `ProjectPermissionValidator`;
- serviços responsáveis pelas regras de negócio.

## 2. Configuração do Spring Security

A configuração está em:

`config/SecurityConfig.java`

O `SecurityConfig` define as regras gerais de segurança da aplicação.

### 2.1. Configurações principais

**CSRF desabilitado**

O CSRF é desabilitado porque a aplicação utiliza autenticação stateless baseada em token, em vez de sessões tradicionais mantidas pelo servidor.

**Sessões stateless**

A configuração utiliza:

`SessionCreationPolicy.STATELESS`

Isso significa que o Spring Security não mantém uma sessão HTTP para identificar o usuário entre requisições.

**Codificação de senhas**

A aplicação utiliza `BCryptPasswordEncoder` como implementação de `PasswordEncoder`.

As senhas são armazenadas como hashes, e não em texto puro.

**Filtro JWT**

O `JwtAuthenticationFilter` é adicionado antes do `UsernamePasswordAuthenticationFilter`, permitindo que o token seja validado e a autenticação seja estabelecida antes do processamento dos endpoints protegidos.

### 2.2. Endpoints públicos e protegidos

Os seguintes endpoints são públicos:

| Endpoint | Finalidade |
|---|---|
| `POST /api/auth/register` | Cadastro de usuário |
| `POST /api/auth/login` | Autenticação |
| `/error` | Tratamento de erros do Spring |

A regra geral é:

- Endpoints públicos podem ser acessados sem autenticação.
- Todos os demais endpoints exigem um usuário autenticado.

Essa regra é definida por `anyRequest().authenticated()`.

### 2.3. Resposta para requisições não autenticadas

O `SecurityConfig` configura um `AuthenticationEntryPoint` que retorna HTTP `401 Unauthorized` quando uma requisição protegida não possui autenticação válida.

Essa resposta é diferente dos erros tratados pelo `GlobalExceptionHandler`, que cuida de exceções da aplicação.

## 3. Cadastro de usuários

O cadastro é disponibilizado por:

`POST /api/auth/register`

A implementação está distribuída entre:

- `UserController`;
- `UserService`;
- `UserRegistrationRequest`;
- `UserResponse`.

### 3.1. Validação dos dados

O DTO `UserRegistrationRequest` utiliza Bean Validation.

| Campo | Regras |
|---|---|
| `name` | Obrigatório, máximo de 100 caracteres |
| `email` | Obrigatório, formato de e-mail válido, máximo de 254 caracteres |
| `password` | Obrigatória, entre 8 e 72 caracteres |

O controller utiliza `@Valid` para acionar as validações.

### 3.2. Processo de cadastro

O `UserService` executa as seguintes operações:

1. Remove espaços extras do e-mail.
2. Converte o e-mail para letras minúsculas.
3. Verifica se já existe um usuário cadastrado com esse e-mail.
4. Codifica a senha utilizando `PasswordEncoder`.
5. Cria a entidade `User`.
6. Persiste o usuário no banco de dados.

Caso o e-mail já esteja registrado, é lançada `EmailAlreadyRegisteredException`.

A exceção é tratada pelo `GlobalExceptionHandler`, que retorna HTTP `409 Conflict`.

O cadastro retorna HTTP `201 Created` com os dados do usuário.

## 4. Login

O login é disponibilizado por:

`POST /api/auth/login`

A implementação está em:

- `UserController`;
- `AuthService`;
- `LoginRequest`;
- `LoginResponse`.

### 4.1. Validação da requisição

O DTO `LoginRequest` exige:

- E-mail obrigatório e em formato válido.
- Senha obrigatória.

### 4.2. Processo de autenticação

O método `AuthService.login()` executa:

1. Normaliza o e-mail, removendo espaços e convertendo-o para letras minúsculas.
2. Busca o usuário pelo e-mail.
3. Verifica a senha informada utilizando `passwordEncoder.matches()`.
4. Gera um JWT caso as credenciais sejam válidas.
5. Retorna o token ao cliente.

Se o usuário não existir ou a senha estiver incorreta, é lançada `BadCredentialsException`.

Nos dois casos, a resposta é HTTP `401 Unauthorized`, com a mesma mensagem:

`Invalid email or password`

Isso evita diferenciar publicamente um e-mail inexistente de uma senha incorreta.

### 4.3. Resposta do login

O `LoginResponse` contém:

- `token`: JWT gerado;
- `tokenType`: tipo de autenticação, informado como `Bearer`;
- `expiresIn`: tempo de expiração informado em segundos.

O valor de `expiresIn` está atualmente fixado em `86400` segundos, equivalentes a 24 horas.

**Atenção:** a validade efetiva do JWT é configurada por `jwt.expiration-ms`. Portanto, os dois valores precisam permanecer alinhados para que a resposta do login represente corretamente a validade real do token.

## 5. Geração e validação do JWT

A implementação está em:

`service/JwtService.java`

### 5.1. Configuração

O serviço recebe duas propriedades:

| Propriedade | Finalidade |
|---|---|
| `jwt.secret` | Chave secreta utilizada para assinatura |
| `jwt.expiration-ms` | Tempo de validade do token em milissegundos |

A chave é decodificada em Base64 e utilizada para criar uma chave HMAC por meio de `Keys.hmacShaKeyFor()`.

A aplicação não deve armazenar o segredo diretamente no repositório. Ele deve ser fornecido por configuração externa, como variável de ambiente.

### 5.2. Geração do token

O método `generateToken(email)` cria um JWT contendo:

- Subject: e-mail do usuário;
- Data de emissão: instante atual;
- Data de expiração: instante atual somado ao tempo configurado;
- Assinatura HMAC.

O e-mail é utilizado como identificador do usuário durante a autenticação.

O token não contém papéis ou permissões do projeto.

### 5.3. Validação do token

O método `isTokenValid()` tenta interpretar as claims do JWT.

Durante esse processo, a biblioteca verifica a assinatura e a validade temporal do token.

Caso ocorra `JwtException` ou `IllegalArgumentException`, o método retorna `false`.

Assim, tokens inválidos, expirados ou com assinatura inválida não são aceitos.

## 6. Filtro de autenticação JWT

A implementação está em:

`config/JwtAuthenticationFilter.java`

O filtro estende `OncePerRequestFilter`, garantindo sua execução uma vez por requisição dentro da cadeia de filtros.

### 6.1. Funcionamento

O filtro executa as seguintes etapas:

1. Lê o cabeçalho HTTP `Authorization`.
2. Verifica se o valor começa com `Bearer `.
3. Extrai o token.
4. Valida o token utilizando `JwtService`.
5. Verifica se já existe uma autenticação no `SecurityContext`.
6. Extrai o e-mail do usuário.
7. Busca o usuário pelo e-mail no banco de dados.
8. Cria um `UsernamePasswordAuthenticationToken`.
9. Armazena a autenticação no `SecurityContextHolder`.

O principal da autenticação é o e-mail do usuário.

Por isso, os controllers conseguem recuperar o usuário autenticado por meio de:

`authentication.getName()`

### 6.2. Token ausente ou inválido

Se o cabeçalho não existir, não utilizar o prefixo `Bearer ` ou apresentar um token inválido, o filtro continua a cadeia sem estabelecer a autenticação.

O acesso a endpoints protegidos será então recusado pelo Spring Security, retornando HTTP `401 Unauthorized`.

Se o token for válido, mas o usuário não for encontrado no banco, também não será estabelecida uma autenticação.

### 6.3. Authorities

O filtro cria a autenticação utilizando uma lista vazia de authorities:

`Collections.emptyList()`

Portanto, os papéis dos usuários nos projetos não são carregados como authorities do Spring Security.

As permissões específicas são verificadas pelas regras de negócio implementadas nos serviços e validadores da aplicação.

## 7. Autorização por projeto

A autorização do Fluxora não se limita a verificar se o usuário está autenticado.

Para acessar recursos de um projeto, o usuário também precisa possuir participação naquele projeto.

As principais implementações estão em:

- `ProjectPermissionValidator`;
- `ProjectPermissionValidatorImpl`;
- `ProjectService`;
- `ProjectMemberService`;
- `TaskService`.

### 7.1. Papéis disponíveis

O enum `ProjectRole` define três papéis:

| Papel | Descrição |
|---|---|
| `OWNER` | Proprietário do projeto |
| `ADMIN` | Administrador do projeto |
| `MEMBER` | Membro do projeto |

Esses papéis são associados à participação do usuário no projeto.

### 7.2. Regras de autorização

O `ProjectPermissionValidatorImpl` centraliza regras relacionadas aos papéis.

| Operação | Permissão |
|---|---|
| Consultar projeto | Ser membro do projeto |
| Atualizar projeto | OWNER ou ADMIN |
| Excluir projeto | Somente OWNER |
| Adicionar membro | OWNER ou ADMIN |
| Adicionar outro OWNER | Não permitido |
| ADMIN adicionar MEMBER | Permitido |
| ADMIN adicionar ADMIN | Não permitido |
| ADMIN adicionar OWNER | Não permitido |
| Remover membro | Somente OWNER |
| Alterar papel de membro | Somente OWNER |

Existem também restrições adicionais:

- Um membro não pode ser removido se for o OWNER.
- O papel do OWNER não pode ser alterado pelas operações de gerenciamento de membros.
- A inclusão de um usuário que já participa do projeto é recusada.

### 7.3. Validação de participação

O método `validateMembership()` verifica se o usuário autenticado existe e se possui participação no projeto.

Se o usuário autenticado não for encontrado no banco, é retornado HTTP `401 Unauthorized`.

Se não houver participação no projeto, é retornado HTTP `404 Not Found`, com a mensagem `Project not found`.

Essa abordagem também evita expor diretamente a existência de projetos aos usuários que não possuem acesso.

## 8. Autorização de tarefas

As operações de tarefas utilizam o e-mail obtido pelo contexto de autenticação.

O `TaskController` repassa esse identificador ao `TaskService`, que verifica a participação do usuário no projeto relacionado à tarefa.

As principais regras são:

- O usuário precisa ser membro do projeto para consultar suas tarefas.
- O usuário precisa ser membro do projeto para criar tarefas.
- O responsável atribuído a uma tarefa precisa pertencer ao mesmo projeto.
- Dependências devem pertencer ao mesmo projeto.
- Operações de atualização, conclusão, reabertura, cancelamento e exclusão verificam a participação no projeto.

**Importante:** nas regras analisadas do `TaskService`, as operações de gerenciamento de tarefas não apresentam restrições distintas para OWNER, ADMIN e MEMBER. A verificação principal é a participação no projeto.

Portanto, não se deve confundir as permissões de gerenciamento do projeto com as permissões de gerenciamento de tarefas.

## 9. Integração entre controllers e serviços

Os controllers recebem o objeto `Authentication` disponibilizado pelo Spring Security.

O identificador utilizado é:

`authentication.getName()`

Esse valor é repassado aos serviços para que as regras de autorização sejam aplicadas.

Exemplo simplificado do fluxo:

```text
Cliente
   |
   | Authorization: Bearer <token>
   v
JwtAuthenticationFilter
   |
   | Valida token e identifica usuário
   v
SecurityContextHolder
   |
   | Authentication
   v
Controller
   |
   | authentication.getName()
   v
Service
   |
   | Verifica participação e permissões
   v
Repository
   |
   v
PostgreSQL
```

Essa separação permite que os controllers cuidem da comunicação HTTP, enquanto os serviços concentram as regras de negócio e autorização.

## 10. Tratamento de erros de autenticação e autorização

Os principais cenários identificados são:

| Situação | Resposta HTTP |
|---|---:|
| Requisição protegida sem autenticação | 401 |
| Token inválido ou expirado | 401 |
| Usuário não encontrado durante a autenticação | 401 |
| Credenciais de login incorretas | 401 |
| Usuário sem participação no projeto | 404 |
| Operação sem papel necessário | 403 |
| E-mail já cadastrado | 409 |
| Dados inválidos na requisição | Dependente do tratamento de validação |

O `GlobalExceptionHandler` trata explicitamente `BadCredentialsException`, retornando HTTP `401`.

Já as requisições protegidas sem autenticação são tratadas pelo `AuthenticationEntryPoint` configurado no `SecurityConfig`.

As validações de permissões utilizam `ResponseStatusException` em diferentes pontos da aplicação, com códigos HTTP específicos.

## 11. Considerações de segurança

Alguns pontos importantes para manter a segurança da aplicação:

- Nunca armazenar senhas em texto puro.
- Utilizar BCrypt para armazenar hashes de senha.
- Manter o segredo JWT fora do código-fonte.
- Utilizar HTTPS em ambientes de produção.
- Manter o tempo de validade do JWT coerente com o valor informado no login.
- Validar a participação do usuário antes de permitir acesso aos recursos de um projeto.
- Não confiar apenas na autenticação: autorização também deve ser aplicada nas operações de negócio.
- Evitar registrar tokens e senhas em logs.

## 12. Resumo

O sistema de autenticação e autorização do Fluxora é baseado em JWT e Spring Security.

O processo de autenticação identifica o usuário por meio do e-mail armazenado no token. O filtro JWT valida o token e estabelece o contexto de segurança da requisição.

A autorização é aplicada principalmente nos serviços, que verificam a participação do usuário nos projetos e, quando necessário, seu papel como OWNER, ADMIN ou MEMBER.

Essa abordagem separa a autenticação, responsabilidade do Spring Security, das regras de autorização específicas do domínio da aplicação.