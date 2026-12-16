# 3. Arquitetura do Backend

## 3.1. Visão geral

O backend do Fluxora utiliza uma arquitetura em camadas, baseada no ecossistema Spring Boot.

A aplicação organiza suas responsabilidades em componentes independentes, facilitando a manutenção, a evolução das funcionalidades e a separação das regras de negócio.

A comunicação entre as camadas ocorre principalmente por meio de Controllers, Services e Repositories.

## 3.2. Estrutura de pacotes

O código-fonte está organizado no pacote principal:

`com.fluxora`

A estrutura atual é composta pelos seguintes pacotes:

```text
com.fluxora
├── config
├── controller
├── dto
│   ├── request
│   └── response
├── entity
├── enums
│   └── converter
├── exception
├── mapper
├── repository
├── service
│   └── recurrence
└── validation
    ├── project
    └── recurrence
```

## 3.3. Camada de configuração — config

Responsável pelas configurações gerais da aplicação.

Principais componentes:

- `JacksonConfig`: configurações relacionadas à serialização e desserialização JSON.
- `JwtAuthenticationFilter`: filtro responsável pelo processamento da autenticação JWT nas requisições.
- `SecurityConfig`: configuração dos mecanismos de segurança e proteção dos endpoints.

## 3.4. Camada de controle — controller

Responsável por disponibilizar os recursos da aplicação por meio de endpoints REST.

Os Controllers recebem as requisições HTTP, encaminham as operações para os Services e retornam as respostas ao cliente.

Principais Controllers:

- `CategoryController`
- `HealthController`
- `NotificationController`
- `ProjectController`
- `ProjectMemberController`
- `ProjectTaskHistoryController`
- `SubtaskController`
- `TaskCommentController`
- `TaskController`
- `TaskDependencyController`
- `TaskHistoryController`
- `UserController`

## 3.5. Camada de transferência de dados — DTO

Os DTOs (Data Transfer Objects) são utilizados para transportar dados entre o cliente e o backend.

A camada está dividida em dois grupos:

### Request

Contém os objetos utilizados para receber dados enviados pelo cliente.

Exemplos:

- `LoginRequest`
- `UserRegistrationRequest`
- `ProjectRequest`
- `TaskRequest`
- `SubtaskRequest`
- `RecurrenceRequest`
- `TaskReminderRequest`
- `TaskCommentRequest`

### Response

Contém os objetos utilizados para estruturar as respostas da API.

Exemplos:

- `LoginResponse`
- `UserResponse`
- `ProjectResponse`
- `TaskResponse`
- `SubtaskResponse`
- `NotificationResponse`
- `TaskDependencyResponse`
- `TaskDependencyStatusResponse`

## 3.6. Camada de entidades — entity

Representa os objetos persistidos no banco de dados por meio do mapeamento objeto-relacional do JPA.

Principais entidades:

- `User`
- `Project`
- `ProjectMember`
- `Category`
- `Task`
- `TaskComment`
- `TaskHistory`
- `TaskDependency`
- `TaskReminder`
- `Notification`
- `RecurrenceSeries`
- `RecurrenceSeriesHistory`

As entidades representam os principais elementos do domínio da aplicação e seus relacionamentos.

## 3.7. Camada de enumerações — enums

Centraliza os conjuntos de valores utilizados pelas regras de negócio.

Exemplos:

- `TaskStatus`
- `TaskPriority`
- `ProjectRole`
- `TaskHistoryAction`
- `TaskReminderStatus`
- `TaskReminderType`
- `RecurrenceFrequency`
- `RecurrenceEndType`
- `RecurrenceSeriesStatus`
- `RecurrenceUpdateScope`
- `RecurrenceCancellationScope`
- `RecurrenceWeekDay`
- `NotificationFilter`

Também existe o pacote `enums.converter`, utilizado para conversões específicas de enumerações durante a persistência.

## 3.8. Camada de exceções — exception

Centraliza o tratamento de erros da aplicação.

Principais componentes:

- `GlobalExceptionHandler`: responsável pelo tratamento global de exceções.
- `TaskNotFoundException`: representa situações em que uma tarefa não é encontrada.
- `EmailAlreadyRegisteredException`: representa tentativas de cadastro com um endereço de e-mail já utilizado.

## 3.9. Camada de mapeamento — mapper

Responsável pela conversão entre objetos utilizados nas diferentes camadas.

Componente identificado:

- `SubtaskMapper`: realiza o mapeamento relacionado às subtarefas.

## 3.10. Camada de persistência — repository

Responsável pelo acesso ao banco de dados.

Os Repositories utilizam Spring Data JPA para executar operações de persistência e consultas.

Principais componentes:

- `UserRepository`
- `ProjectRepository`
- `ProjectMemberRepository`
- `CategoryRepository`
- `TaskRepository`
- `TaskCommentRepository`
- `TaskHistoryRepository`
- `TaskDependencyRepository`
- `TaskReminderRepository`
- `NotificationRepository`
- `RecurrenceSeriesRepository`
- `RecurrenceSeriesHistoryRepository`

## 3.11. Camada de serviços — service

Contém a implementação das regras de negócio da aplicação.

Os Services coordenam as operações, validam condições de negócio e utilizam os Repositories para acessar os dados.

Principais componentes:

- `AuthService`
- `UserService`
- `ProjectService`
- `ProjectMemberService`
- `CategoryService`
- `TaskService`
- `SubtaskService`
- `TaskCommentService`
- `TaskHistoryService`
- `TaskDependencyService`
- `TaskReminderService`
- `TaskReminderProcessingService`
- `TaskReminderScheduler`
- `NotificationService`
- `JwtService`

### 3.11.1. Serviços de recorrência

As funcionalidades de recorrência possuem um subpacote específico:

`com.fluxora.service.recurrence`

Componentes:

- `RecurrenceService`: responsável pelas regras de negócio das tarefas recorrentes.
- `RecurrenceDateCalculator`: responsável pelos cálculos das datas das ocorrências.

## 3.12. Camada de validação — validation

Centraliza validações específicas do domínio.

### Validações de projetos

O pacote `validation.project` contém:

- `ProjectPermissionValidator`
- `ProjectPermissionValidatorImpl`

Esses componentes são utilizados para validar permissões relacionadas aos projetos.

### Validações de recorrência

O pacote `validation.recurrence` contém validadores específicos para as regras de recorrência, incluindo:

- Validação das configurações de recorrência.
- Validação das datas de início.
- Validação das atualizações de séries recorrentes.
- Validação de fuso horário.
- Validação das configurações de recorrência de tarefas.

## 3.13. Fluxo de execução de uma requisição

O fluxo geral de uma operação na API segue esta estrutura:

```text
Cliente HTTP
     |
     v
Controller
     |
     v
Service
     |
     v
Repository
     |
     v
PostgreSQL
```

O Controller recebe a requisição e encaminha os dados ao Service.

O Service executa as regras de negócio e utiliza o Repository quando precisa consultar ou modificar informações persistidas.

O Repository realiza a comunicação com o banco de dados.

Após a execução, o resultado retorna pelas camadas até o Controller, que produz a resposta HTTP.

Os DTOs são utilizados para estruturar os dados recebidos e enviados pela API.

## 3.14. Classe principal

A inicialização da aplicação ocorre por meio da classe:

`FluxoraApplication`

Localizada em:

`src/main/java/com/fluxora/FluxoraApplication.java`

Essa classe representa o ponto de entrada da aplicação Spring Boot.

## 3.15. Considerações arquiteturais

A organização do backend busca manter separadas as responsabilidades de:

- Exposição dos recursos HTTP.
- Implementação das regras de negócio.
- Persistência dos dados.
- Representação das entidades.
- Transferência de informações.
- Segurança e autenticação.
- Validação das operações.
- Tratamento de exceções.

Essa separação facilita a evolução independente das funcionalidades e contribui para a testabilidade e manutenção do sistema.