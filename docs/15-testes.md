# Testes

## 1. Visão geral

O Fluxora possui uma suíte de testes automatizados para verificar o funcionamento das principais partes do backend.

Os testes estão localizados em:

```text
src/test/java/com/fluxora/
```

A estrutura acompanha a organização do código principal, separando testes de controllers, services, entities, repositories, DTOs, validações e outros componentes.

Os principais objetivos são:

- Verificar as regras de negócio.
- Validar o comportamento dos endpoints REST.
- Testar autenticação e autorização.
- Garantir a integridade das operações com o banco de dados.
- Identificar regressões durante a evolução do sistema.
- Verificar cenários válidos e inválidos.

## 2. Tecnologias utilizadas

A suíte de testes utiliza ferramentas integradas ao ecossistema Spring Boot.

| Tecnologia | Finalidade |
|---|---|
| JUnit 5 | Estrutura e execução dos testes. |
| Mockito | Criação de mocks e simulação de dependências. |
| Spring Boot Test | Testes de integração com o contexto da aplicação. |
| Spring MVC Test | Testes dos controllers e endpoints HTTP. |
| Spring Data JPA Test | Testes de repositories e persistência. |
| Spring Security Test | Apoio aos testes relacionados à segurança. |
| Testcontainers | Execução de dependências, como PostgreSQL, em containers. |
| Maven Surefire | Execução dos testes durante o ciclo de build Maven. |

## 3. Organização dos testes

Os testes estão organizados em pacotes que representam as responsabilidades dos componentes da aplicação.

### 3.1. Configuração e segurança

Localização:

```text
src/test/java/com/fluxora/config/
```

Contém testes relacionados à configuração de segurança e autenticação JWT.

Exemplo:

- `JwtAuthenticationIntegrationTest`

Esse tipo de teste verifica o comportamento da autenticação integrada à aplicação, incluindo o processamento de tokens JWT.

### 3.2. Controllers

Localização:

```text
src/test/java/com/fluxora/controller/
```

Contém testes dos endpoints REST.

Entre as classes identificadas estão:

- `CategoryControllerTest`
- `NotificationControllerTest`
- `ProjectTaskHistoryControllerTest`
- `SubtaskControllerTest`
- `TaskCommentControllerTest`
- `TaskControllerTest`
- `TaskHistoryControllerTest`

Esses testes verificam aspectos como:

- Métodos HTTP e rotas.
- Códigos de resposta.
- Validação dos parâmetros.
- Comportamento dos endpoints.
- Integração entre controllers e services simulados.

Também existem testes de integração de controllers, como:

- `AuthIntegrationTest`
- `TaskDependencyControllerTest`

### 3.3. DTOs

Localização:

```text
src/test/java/com/fluxora/dto/
```

Verificam os objetos utilizados na comunicação entre a API e seus clientes.

Exemplos:

- `RecurrenceCancellationRequestTest`
- `RecurrenceRequestTest`
- `SubtaskRequestTest`
- `TaskRequestTest`
- `TaskResponseTest`

Esses testes verificam principalmente regras de validação, construção e representação dos dados.

### 3.4. Entidades

Localização:

```text
src/test/java/com/fluxora/entity/
```

Verificam o comportamento das entidades e suas regras de domínio.

Exemplos:

- `NotificationTest`
- `ProjectTest`
- `RecurrenceSeriesTest`
- `TaskCommentTest`
- `TaskHistoryTest`
- `TaskReminderTest`
- `TaskTest`

Esses testes ajudam a garantir que as regras importantes permaneçam válidas independentemente da camada que utiliza as entidades.

### 3.5. Repositories

Localização:

```text
src/test/java/com/fluxora/repository/
```

Verificam consultas e operações de persistência.

Entre as classes identificadas estão:

- `ProjectMemberRepositoryIntegrationTest`
- `ProjectMemberRepositoryTest`
- `ProjectRepositoryTest`
- `TaskCommentRepositoryIntegrationTest`
- `TaskDependencyRepositoryTest`
- `TaskHistoryRepositoryIntegrationTest`
- `TaskReminderIntegrationTest`
- `TaskRepositoryIntegrationTest`

Esses testes verificam consultas derivadas, consultas JPQL, consultas SQL nativas, relacionamentos e operações com o banco de dados.

### 3.6. Services

Localização:

```text
src/test/java/com/fluxora/service/
```

Contém testes das regras de negócio e dos fluxos de aplicação.

Entre as classes identificadas estão:

- `AuthServiceTest`
- `CategoryServiceTest`
- `NotificationServiceTest`
- `NotificationSecurityIntegrationTest`
- `ProjectMemberServiceTest`
- `ProjectServiceTest`
- `SubtaskServiceTest`
- `TaskCommentServiceTest`
- `TaskDependencyServiceTest`
- `TaskServiceTest`

Os testes de services verificam cenários de sucesso, erros de negócio, permissões, persistência e integração entre componentes.

#### Serviços de recorrência

Localização:

```text
src/test/java/com/fluxora/service/recurrence/
```

Classes identificadas:

- `RecurrenceDateCalculatorTest`
- `RecurrenceServiceTest`

Esses testes verificam cálculos de datas e regras relacionadas à criação, atualização, geração e cancelamento de ocorrências recorrentes.

### 3.7. Validadores

Localização:

```text
src/test/java/com/fluxora/validation/
```

Os validadores possuem testes próprios para garantir o funcionamento das regras de entrada e autorização.

No pacote de projetos:

- `ProjectPermissionValidatorImplTest`

No pacote de recorrências:

- `RecurrenceRequestValidatorTest`
- `RecurrenceStartDateValidatorTest`
- `RecurrenceUpdateRequestValidatorTest`
- `TaskRecurrenceValidatorTest`
- `TimezoneValidatorTest`

Esses testes verificam regras que envolvem permissões, datas, fusos horários e configurações de recorrência.

### 3.8. Mappers

Localização:

```text
src/test/java/com/fluxora/mapper/
```

Exemplo:

- `SubtaskMapperTest`

Verifica a conversão dos dados entre entidades e objetos de resposta.

## 4. Tipos de testes utilizados

O projeto utiliza diferentes níveis de teste.

### 4.1. Testes unitários

Verificam uma unidade específica do sistema, isolando suas dependências.

São utilizados principalmente nos services, entidades, validadores, DTOs e mappers.

O Mockito permite simular repositories e outros serviços, evitando depender de componentes externos durante esses testes.

Anotações encontradas:

- `@Mock`
- `@Test`

### 4.2. Testes de controllers

Utilizam o suporte de testes do Spring MVC para verificar o comportamento dos endpoints sem necessariamente iniciar toda a aplicação.

Uma das anotações utilizadas é:

```java
@WebMvcTest
```

Também foi identificado:

```java
@AutoConfigureMockMvc(addFilters = false)
```

Essa configuração permite testar o comportamento MVC sem executar os filtros de segurança nesses testes específicos.

As dependências dos controllers são substituídas por mocks utilizando:

```java
@MockitoBean
```

### 4.3. Testes de integração

Verificam o funcionamento conjunto de diferentes componentes da aplicação.

Utilizam:

```java
@SpringBootTest
```

Também foram identificados testes com:

```java
@AutoConfigureMockMvc
```

Esses testes permitem verificar fluxos mais completos, incluindo integração com Spring Security, controllers, services e persistência.

Exemplos:

- `AuthIntegrationTest`
- `ProjectAuthorizationIntegrationTest`
- `TaskAuthorizationIntegrationTest`
- `UserRegistrationIntegrationTest`
- `NotificationSecurityIntegrationTest`

### 4.4. Testes de repositories

Utilizam:

```java
@DataJpaTest
```

Essa anotação permite testar a camada de persistência com a configuração específica do Spring Data JPA.

São utilizados para verificar consultas, filtros, relacionamentos e operações com o banco de dados.

### 4.5. Testes com banco de dados em container

O projeto possui dependências do Testcontainers para testes com PostgreSQL.

As anotações identificadas incluem:

- `@Testcontainers`
- `@Container`

Esse recurso permite executar testes utilizando uma instância real do PostgreSQL em container, aproximando o ambiente de teste do banco utilizado pela aplicação.

### 4.6. Testes transacionais

Também foram identificados testes com:

```java
@Transactional
```

Essa anotação permite executar os testes dentro de uma transação gerenciada pelo Spring, conforme a configuração do teste.

Isso é especialmente útil em testes que envolvem persistência e operações relacionadas.

### 4.7. Testes de autorização

O projeto possui testes específicos para verificar se usuários conseguem executar somente as operações permitidas.

Exemplos:

- `ProjectAuthorizationIntegrationTest`
- `TaskAuthorizationIntegrationTest`
- `NotificationSecurityIntegrationTest`

Esses testes são importantes porque o Fluxora possui regras de acesso baseadas na autenticação e na participação do usuário nos projetos.

## 5. Anotações e recursos utilizados

O levantamento dos arquivos de teste identificou as seguintes anotações e recursos:

| Anotação ou recurso | Utilização |
|---|---|
| `@Test` | Define um método de teste. |
| `@SpringBootTest` | Inicializa o contexto da aplicação para testes de integração. |
| `@WebMvcTest` | Configura testes focados na camada MVC. |
| `@DataJpaTest` | Configura testes focados na persistência JPA. |
| `@Transactional` | Executa operações dentro de uma transação. |
| `@Mock` | Cria dependências simuladas com Mockito. |
| `@MockitoBean` | Substitui beans do contexto Spring por mocks. |
| `@MockitoSpyBean` | Cria um spy de um bean do contexto Spring. |
| `@AutoConfigureMockMvc` | Configura o MockMvc para testes HTTP. |
| `@Testcontainers` | Habilita o suporte do Testcontainers. |
| `@Container` | Identifica containers gerenciados pelo Testcontainers. |

## 6. Execução dos testes

Os testes são executados pelo Maven utilizando o Maven Wrapper.

No PowerShell, dentro da raiz do projeto:

### 6.1. Executar todos os testes

```powershell
.\mvnw test
```

Esse comando executa a suíte completa de testes.

### 6.2. Executar uma classe específica

```powershell
.\mvnw -Dtest=TaskServiceTest test
```

Substitua `TaskServiceTest` pelo nome da classe desejada.

### 6.3. Executar testes de um conjunto específico

Também é possível executar classes relacionadas a uma funcionalidade específica, utilizando os padrões de seleção do Maven Surefire.

Exemplo:

```powershell
.\mvnw -Dtest="*Dependency*Test" test
```

Esse comando seleciona classes cujo nome corresponde ao padrão informado.

### 6.4. Consultar os relatórios

Após a execução, os relatórios do Maven Surefire ficam em:

```text
target/surefire-reports/
```

Essa pasta contém informações sobre a execução, incluindo testes executados, falhas, erros e duração.

## 7. Resultado da suíte de testes

Na execução completa registrada em 16 de dezembro de 2026, o projeto apresentou:

| Indicador | Resultado |
|---|---:|
| Testes executados | 1.199 |
| Falhas | 0 |
| Erros | 0 |
| Ignorados | 0 |
| Resultado | BUILD SUCCESS |

A execução foi concluída com sucesso em aproximadamente 2 minutos e 34 segundos.

Esse resultado demonstra que, naquela execução, todos os testes da suíte foram concluídos sem falhas ou erros.

É importante observar que esse resultado representa o estado do projeto naquele momento. Alterações futuras no código devem ser acompanhadas de novas execuções da suíte.

## 8. Boas práticas para manutenção

Para manter a confiabilidade do projeto, recomenda-se:

1. Criar testes para novas funcionalidades antes de considerar sua implementação concluída.
2. Testar cenários de sucesso e de falha.
3. Verificar permissões de acesso em operações que envolvem dados de usuários e projetos.
4. Criar testes de integração para fluxos que dependem de múltiplas camadas.
5. Utilizar testes de repository para validar consultas complexas.
6. Executar a suíte completa antes de integrar alterações importantes.
7. Consultar os relatórios do Maven quando ocorrer alguma falha.
8. Evitar testes dependentes da ordem de execução.
9. Manter os testes de regras de negócio isolados sempre que possível.
10. Garantir que alterações em entidades e migrations sejam acompanhadas de testes de persistência.

## 9. Limitações e melhorias futuras

A estrutura atual possui diferentes níveis de testes e uma suíte extensa.

Algumas melhorias podem fortalecer ainda mais a qualidade do projeto:

### 9.1. Relatório de cobertura

A quantidade de testes não representa necessariamente a cobertura de todo o código.

Uma melhoria seria adicionar uma ferramenta como JaCoCo para medir:

- Cobertura de linhas.
- Cobertura de métodos.
- Cobertura de branches.
- Classes ainda não testadas.

### 9.2. Testes de contrato da API

Seria possível ampliar os testes para verificar de forma sistemática os contratos HTTP, incluindo:

- Estrutura dos objetos JSON.
- Códigos de status.
- Campos obrigatórios.
- Formato das respostas de erro.
- Compatibilidade entre DTOs e endpoints.

### 9.3. Testes de concorrência

Funcionalidades como recorrência e dependências entre tarefas utilizam bloqueios pessimistas e operações transacionais.

Testes específicos de concorrência podem ajudar a verificar o comportamento quando múltiplas requisições tentam alterar os mesmos recursos simultaneamente.

### 9.4. Integração contínua

Uma evolução importante seria configurar um pipeline de CI para executar automaticamente:

```powershell
.\mvnw test
```

a cada alteração enviada ao repositório.

Assim, falhas nos testes seriam identificadas antes da integração de novas funcionalidades.

## 10. Considerações finais

O Fluxora possui uma suíte de testes organizada por responsabilidade, utilizando testes unitários, testes MVC, testes de integração e testes de persistência.

A combinação de JUnit, Mockito, Spring Boot Test e Testcontainers permite verificar diferentes aspectos do backend.

Na execução completa registrada em 16 de dezembro de 2026, foram executados 1.199 testes, todos com sucesso.

A continuidade dessa estratégia é importante para preservar a estabilidade do sistema conforme novas funcionalidades forem adicionadas.