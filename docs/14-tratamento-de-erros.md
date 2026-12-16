# 14. Tratamento de erros

## 1. Visão geral

O Fluxora utiliza diferentes mecanismos para tratar erros e retornar respostas HTTP adequadas à situação.

O tratamento está distribuído entre:

- `GlobalExceptionHandler`: tratamento centralizado de algumas exceções da aplicação.
- `ResponseStatusException`: exceções lançadas diretamente pelos serviços e controladores com um status HTTP específico.
- Bean Validation: validação dos dados recebidos nos DTOs.
- Spring Security: tratamento de falhas de autenticação e autorização.

O objetivo é informar ao cliente da API quando uma operação não pode ser concluída, utilizando códigos HTTP apropriados.

## 2. Tratamento centralizado

A classe `GlobalExceptionHandler` está anotada com `@RestControllerAdvice`.

Isso permite interceptar exceções lançadas durante o processamento das requisições e convertê-las em respostas HTTP.

Atualmente, ela trata cinco tipos de exceção.

### 2.1. TaskNotFoundException

Retorna HTTP `404 Not Found`.

É utilizada quando uma tarefa não é encontrada.

Exemplo de resposta:

```json
{
  "error": "Task not found: 10"
}
```

### 2.2. EmailAlreadyRegisteredException

Retorna HTTP `409 Conflict`.

É utilizada quando alguém tenta cadastrar um endereço de e-mail que já está registrado.

Exemplo:

```json
{
  "error": "The email is already registered: usuario@email.com"
}
```

A exceção é lançada pelo `UserService` durante o cadastro.

### 2.3. BadCredentialsException

Retorna HTTP `401 Unauthorized`.

É utilizada quando as credenciais informadas no login são inválidas.

A mensagem retornada é genérica, evitando diferenciar se o e-mail ou a senha está incorreto.

Exemplo:

```json
{
  "error": "Invalid email or password"
}
```

### 2.4. IllegalArgumentException

Retorna HTTP `400 Bad Request`.

É utilizada quando um argumento recebido ou uma operação apresenta um valor inválido.

Exemplo:

```json
{
  "error": "Category name is mandatory"
}
```

Essa exceção aparece em diferentes partes da aplicação, incluindo validações de entidades e serviços.

### 2.5. IllegalStateException

Também retorna HTTP `400 Bad Request`.

É utilizada quando uma operação não pode ser executada devido ao estado atual de um objeto ou recurso.

Exemplo:

```json
{
  "error": "Only active recurrence series can be updated"
}
```

No Fluxora, esse tipo de exceção aparece principalmente nas operações de recorrência.

## 3. Exceções lançadas diretamente pelos serviços

Além das exceções tratadas pelo `GlobalExceptionHandler`, diversos serviços utilizam `ResponseStatusException`.

Essa exceção permite definir diretamente o status HTTP e a mensagem que devem ser retornados.

Entre os status encontrados no código estão:

| Status | Nome | Situação |
|---|---|---|
| 400 | Bad Request | Dados ou parâmetros inválidos, regras de negócio não atendidas |
| 401 | Unauthorized | Usuário não autenticado ou não encontrado no contexto da operação |
| 403 | Forbidden | Usuário autenticado sem permissão para executar a operação |
| 404 | Not Found | Recurso inexistente ou não acessível |
| 409 | Conflict | Conflito com o estado atual do recurso ou regra de negócio |

Exemplos encontrados:

- Categoria duplicada: `409 Conflict`.
- Projeto ou tarefa não encontrado: `404 Not Found`.
- Usuário autenticado não encontrado: `401 Unauthorized`.
- Tentativa de alterar um membro sem permissão: `403 Forbidden`.
- Dependência inválida entre tarefas: `409 Conflict`.
- Prazo inválido para uma tarefa recorrente: `400 Bad Request`.

O Spring trata `ResponseStatusException` e utiliza o status HTTP informado na exceção.

Diferentemente das exceções tratadas pelo `GlobalExceptionHandler`, essas respostas seguem o formato de erro padrão do Spring, não necessariamente o formato simples `{ "error": "..." }`.

## 4. Validação de requisições

Os controladores utilizam a anotação `@Valid` nos corpos das requisições que possuem DTOs de entrada.

As validações são implementadas com Jakarta Bean Validation.

Algumas anotações utilizadas:

| Anotação | Finalidade |
|---|---|
| `@NotNull` | Impede valores nulos |
| `@NotBlank` | Impede textos nulos, vazios ou compostos apenas por espaços |
| `@Email` | Verifica o formato do endereço de e-mail |
| `@Size` | Define limites de tamanho |
| `@Positive` | Exige um número positivo |
| `@Valid` | Ativa a validação de objetos aninhados |

Exemplos de validações:

**Cadastro de usuário**
- Nome obrigatório, com até 100 caracteres.
- E-mail obrigatório, com formato válido e até 254 caracteres.
- Senha obrigatória, entre 8 e 72 caracteres.

**Criação de projeto**
- Nome obrigatório, com até 100 caracteres.
- Descrição com até 1.000 caracteres.

**Criação de tarefa**
- Título obrigatório, com até 150 caracteres.
- Descrição com até 1.000 caracteres.
- Validação adicional para os dados de recorrência.

**Comentários**
- Conteúdo obrigatório, com até 5.000 caracteres.

Quando uma requisição não atende às validações, o Spring gera uma exceção de validação, como `MethodArgumentNotValidException`.

### 4.1. Formato das respostas de validação

O `GlobalExceptionHandler` atual não possui um método específico para tratar `MethodArgumentNotValidException`.

Portanto, erros de validação não são convertidos pelo handler para o formato padronizado:

```json
{
  "error": "..."
}
```

Nesses casos, a resposta segue o tratamento padrão do Spring Boot, cujo formato pode variar conforme a configuração da aplicação e a versão do framework.

Esse comportamento é diferente daquele utilizado para `IllegalArgumentException` e `IllegalStateException`.

## 5. Erros de autenticação e autorização

O Spring Security também participa do tratamento de erros.

Na configuração atual:

- Requisições sem autenticação válida para rotas protegidas retornam `401 Unauthorized`.
- Requisições autenticadas que não possuem permissão suficiente podem retornar `403 Forbidden`, conforme as regras de autorização executadas pelos serviços.
- As rotas de cadastro e login são públicas.
- As demais rotas exigem autenticação.

A falha de login por credenciais inválidas é tratada pelo `GlobalExceptionHandler`, que retorna uma mensagem genérica.

As falhas de autenticação interceptadas pelo filtro de segurança são tratadas pelo mecanismo de autenticação configurado no `SecurityConfig`, não pelo handler de exceções da aplicação.

## 6. Validações de parâmetros nos controladores

Alguns controladores realizam validações diretamente antes de chamar os serviços.

Essas verificações utilizam `ResponseStatusException`.

Exemplos:

### Paginação

Nos endpoints que implementam validação explícita de paginação:

- `page` não pode ser negativo.
- `size` deve ser maior que zero.

Quando essas condições não são atendidas, é retornado `400 Bad Request`.

### Ordenação

Alguns endpoints permitem ordenar os resultados por campos específicos.

A aplicação verifica se o campo solicitado está na lista de campos permitidos.

Também valida a direção da ordenação, aceitando os valores reconhecidos pelo Spring Data, como `asc` e `desc`.

Campos ou direções inválidos resultam em `400 Bad Request`.

Essa validação está presente, por exemplo, nos endpoints de tarefas, comentários e históricos.

Nem todos os endpoints paginados possuem essas mesmas verificações explícitas. Alguns recebem `Pageable` diretamente do Spring Data.

## 7. Principais exceções por funcionalidade

A tabela apresenta exemplos de situações tratadas pelas diferentes funcionalidades.

| Funcionalidade | Situação | Status esperado |
|---|---|---|
| Autenticação | Credenciais inválidas | 401 |
| Usuários | E-mail já cadastrado | 409 |
| Projetos | Projeto não encontrado ou não acessível | 404 |
| Projetos | Operação sem permissão | 403 |
| Membros | Membro já associado ao projeto | 409 |
| Categorias | Categoria duplicada | 409 |
| Tarefas | Tarefa não encontrada | 404 |
| Tarefas | Dados inválidos | 400 |
| Subtarefas | Subtarefa não pertence à tarefa informada | 404 |
| Comentários | Comentário não encontrado | 404 |
| Dependências | Dependência duplicada ou ciclo detectado | 409 |
| Dependências | Tarefas de projetos diferentes | 409 |
| Recorrências | Série em estado incompatível com a operação | 400 |
| Lembretes | Usuário sem permissão para configurar lembretes | 403 |
| Notificações | Notificação não encontrada ou não pertence ao usuário | 404 |

Os status apresentados refletem as regras identificadas nos serviços e controladores. A resposta final também depende do caminho pelo qual a exceção é lançada e tratada.

## 8. Limitações atuais

O tratamento de erros funciona, mas existem oportunidades para melhorar sua consistência.

### 8.1. Ausência de formato único

Atualmente existem pelo menos dois formatos de resposta:

- Formato simples utilizado pelo `GlobalExceptionHandler`:

```json
{
  "error": "Mensagem do erro"
}
```

- Formato padrão do Spring para exceções como `ResponseStatusException` e erros de validação.

Isso significa que o cliente da API precisa considerar diferentes estruturas para interpretar erros.

### 8.2. Validação sem tratamento centralizado específico

O `GlobalExceptionHandler` não possui um método dedicado para erros de validação.

Seria interessante tratar `MethodArgumentNotValidException` e retornar mensagens claras sobre os campos inválidos.

### 8.3. Ausência de identificador de erro

As respostas atuais não possuem um código interno que identifique cada tipo de erro.

Um código como `TASK_NOT_FOUND`, `EMAIL_ALREADY_REGISTERED` ou `INVALID_RECURRENCE` facilitaria o tratamento no frontend.

### 8.4. Ausência de tratamento geral

Não existe atualmente um método genérico no `GlobalExceptionHandler` para capturar exceções inesperadas.

Erros não tratados seguem o comportamento padrão do Spring Boot.

É importante evitar retornar detalhes internos de exceções inesperadas ao cliente.

### 8.5. Consistência semântica dos status

O handler converte toda `IllegalStateException` em `400 Bad Request`.

Isso funciona para as regras atuais, mas nem toda condição de estado inválido necessariamente representa um erro de requisição. Conforme a evolução do projeto, pode ser interessante criar exceções específicas para representar conflitos de estado com `409 Conflict`.

## 9. Melhorias recomendadas

Para uma evolução futura, recomenda-se:

1. Criar um formato único de resposta de erro, por exemplo, com `timestamp`, `status`, `error`, `message` e `path`.
2. Tratar explicitamente erros de validação dos DTOs.
3. Criar códigos internos para os principais erros de negócio.
4. Adicionar tratamento para exceções inesperadas, sem expor detalhes internos.
5. Avaliar a criação de exceções específicas para conflitos de negócio.
6. Padronizar as mensagens de erro e o idioma utilizado nas respostas.
7. Criar testes para verificar tanto o status HTTP quanto o corpo das respostas.

## 10. Resumo

O Fluxora utiliza uma combinação de tratamento centralizado, exceções com status HTTP explícito, Bean Validation e mecanismos do Spring Security.

O `GlobalExceptionHandler` cobre as exceções mais comuns da aplicação, enquanto os serviços utilizam `ResponseStatusException` para representar erros específicos das operações.

A estrutura atual atende às principais necessidades do backend, mas a padronização das respostas e o tratamento explícito das falhas de validação são melhorias importantes para facilitar a integração com o frontend e a manutenção da API.