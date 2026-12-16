# Fluxora

**Gerenciamento de projetos e tarefas com organização, produtividade e controle.**

O Fluxora é uma API REST desenvolvida em Java com Spring Boot, voltada ao gerenciamento de projetos e tarefas. A aplicação oferece recursos para organizar atividades, acompanhar seu progresso, gerenciar equipes e automatizar processos por meio de tarefas recorrentes, lembretes e dependências entre tarefas.

O projeto foi desenvolvido com foco em boas práticas de desenvolvimento backend, organização em camadas, segurança, persistência de dados e testes automatizados.

---

## Funcionalidades

### Autenticação e usuários
- Cadastro de usuários.
- Autenticação utilizando JWT.
- Criptografia de senhas com BCrypt.
- Controle de acesso a endpoints protegidos.

### Projetos e membros
- Criação, consulta, atualização e exclusão de projetos.
- Gerenciamento de membros dos projetos.
- Controle de permissões por função:
    - OWNER
    - ADMIN
    - MEMBER
- Listagem paginada de projetos e membros.

### Gerenciamento de tarefas
- Criação, consulta, atualização e exclusão de tarefas.
- Atribuição de tarefas a usuários.
- Controle de status:
    - TODO
    - IN_PROGRESS
    - DONE
    - CANCELED
- Controle de prioridades.
- Organização por categorias.
- Filtros por status, prioridade, categoria e período.
- Consulta de tarefas atrasadas, com vencimento no dia e próximas do vencimento.
- Estatísticas de tarefas.

### Subtarefas e checklists
- Criação de subtarefas.
- Atualização de subtarefas.
- Acompanhamento individual do status.
- Sincronização do status da tarefa principal com suas subtarefas.
- Registro de alterações no histórico.

### Tarefas recorrentes
- Recorrência diária, semanal e mensal.
- Configuração de intervalos.
- Definição de dias da semana.
- Encerramento por quantidade de ocorrências ou data.
- Atualização de uma ocorrência específica ou da ocorrência atual e futuras.
- Cancelamento de ocorrências ou de séries inteiras.
- Geração automática da próxima ocorrência após a conclusão.

### Lembretes e notificações
- Configuração de lembretes associados às tarefas.
- Diferentes intervalos de antecedência.
- Processamento automático de lembretes pendentes.
- Geração de notificações.
- Consulta de notificações não lidas e lidas.
- Marcação individual ou em lote como lidas.

### Dependências entre tarefas
- Definição de tarefas predecessoras.
- Identificação de tarefas bloqueadas.
- Consulta de dependências e tarefas dependentes.
- Prevenção de dependências circulares.
- Notificações quando uma tarefa é desbloqueada.

### Histórico e comentários
- Registro de alterações nas tarefas.
- Histórico de alterações dos projetos.
- Comentários associados às tarefas.
- Identificação do autor e data das alterações.

---

## Tecnologias utilizadas

| Tecnologia | Finalidade |
|---|---|
| Java 21 | Linguagem de programação |
| Spring Boot 3.5.16 | Framework principal |
| Spring Web | Desenvolvimento da API REST |
| Spring Data JPA | Persistência de dados |
| Hibernate | ORM |
| Spring Security | Autenticação e autorização |
| JWT (JJWT 0.12.6) | Autenticação baseada em tokens |
| BCrypt | Hash de senhas |
| PostgreSQL | Banco de dados relacional |
| Flyway | Versionamento do banco de dados |
| Bean Validation | Validação de dados |
| Maven | Gerenciamento de dependências e build |
| JUnit 5 | Testes automatizados |
| Mockito | Simulação de dependências nos testes |
| Testcontainers | Testes de integração com banco de dados |

---

## Arquitetura

O projeto utiliza arquitetura em camadas, separando responsabilidades entre os principais componentes:

```text
src/main/java/com/fluxora/
│
├── config/
│   ├── JacksonConfig
│   ├── JwtAuthenticationFilter
│   └── SecurityConfig
│
├── controller/
│   └── Endpoints REST
│
├── dto/
│   ├── request/
│   └── response/
│
├── entity/
│   └── Entidades JPA
│
├── enums/
│   └── Enumerações
│
├── exception/
│   └── Tratamento de exceções
│
├── mapper/
│   └── Conversão de entidades e DTOs
│
├── repository/
│   └── Acesso aos dados
│
├── service/
│   └── Regras de negócio
│
└── validation/
    └── Validadores personalizados
```

### Fluxo de uma requisição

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

Os controllers recebem as requisições HTTP, os services concentram as regras de negócio e os repositories realizam o acesso ao banco de dados.

Os DTOs são utilizados para separar os contratos da API das entidades persistidas.

---

## Banco de dados

O Fluxora utiliza PostgreSQL e Flyway para gerenciar a evolução do esquema do banco.

As migrations estão localizadas em:

```text
src/main/resources/db/migration/
```

Atualmente, o projeto possui 16 migrations, contemplando a criação e evolução das estruturas relacionadas a:

- Usuários.
- Projetos e membros.
- Tarefas e categorias.
- Subtarefas.
- Histórico e comentários.
- Séries de recorrência.
- Lembretes e notificações.
- Dependências entre tarefas.

As migrations são executadas automaticamente durante a inicialização da aplicação.

---

## Segurança

A API utiliza Spring Security e autenticação baseada em JWT.

Principais características:

- Cadastro e login públicos.
- Endpoints protegidos por autenticação.
- Senhas armazenadas com BCrypt.
- Tokens JWT assinados.
- Controle de permissões de acordo com a participação do usuário nos projetos.
- Validação de acesso aos recursos pertencentes aos projetos.

Para acessar endpoints protegidos, é necessário enviar o token no cabeçalho:

```http
Authorization: Bearer <token>
```

---

## Como executar o projeto

### 1. Pré-requisitos

- Java JDK 21.
- PostgreSQL.
- Git.

O projeto possui Maven Wrapper, portanto não é necessário instalar Maven separadamente.

### 2. Clonar o repositório

```bash
git clone <URL_DO_REPOSITORIO>
```

Entrar na pasta:

```bash
cd fluxora
```

### 3. Criar o banco de dados

No PostgreSQL, execute:

```sql
CREATE DATABASE fluxora;
```

Configuração utilizada:

| Propriedade | Valor |
|---|---|
| Host | localhost |
| Porta | 5432 |
| Banco | fluxora |
| Usuário | postgres |

### 4. Configurar as variáveis de ambiente

A aplicação necessita de duas variáveis:

| Variável | Descrição |
|---|---|
| `POSTGRES_PASSWORD` | Senha do PostgreSQL |
| `JWT_SECRET` | Chave secreta para assinatura dos tokens JWT |

No PowerShell:

```powershell
$env:POSTGRES_PASSWORD = "SUA_SENHA_DO_POSTGRES"
```

Gerar uma chave JWT aleatória:

```powershell
$bytes = [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

Essas variáveis ficam disponíveis somente na sessão atual do terminal.

### 5. Executar a aplicação

No Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

A aplicação será iniciada na porta padrão `8080`.

O Flyway executará automaticamente as migrations pendentes.

### 6. Verificar a aplicação

Acesse:

```http
GET http://localhost:8080/api/health
```

Resposta esperada:

```json
{
  "status": "UP",
  "application": "Fluxora"
}
```

---

## Testes

O projeto possui uma suíte de testes automatizados que contempla:

- Testes unitários de services.
- Testes de entidades e regras de domínio.
- Testes de DTOs e validações.
- Testes de controllers.
- Testes de repositories.
- Testes de autenticação e autorização.
- Testes de integração.

Para executar todos os testes:

```powershell
.\mvnw.cmd test
```

Para executar uma classe específica:

```powershell
.\mvnw.cmd -Dtest=TaskServiceTest test
```

### Resultado dos testes

Na execução realizada em 16/12/2026:

| Indicador | Resultado |
|---|---:|
| Testes executados | 1.199 |
| Falhas | 0 |
| Erros | 0 |
| Ignorados | 0 |
| Resultado | BUILD SUCCESS |

---

## Documentação

A documentação técnica completa está disponível na pasta [`docs/`](docs/).

| Documento | Conteúdo |
|---|---|
| 01 | Introdução |
| 02 | Tecnologias |
| 03 | Arquitetura |
| 04 | Banco de dados |
| 05 | Autenticação e autorização |
| 06 | Usuários |
| 07 | Projetos |
| 08 | Tarefas |
| 09 | Subtarefas e checklists |
| 10 | Tarefas recorrentes |
| 11 | Lembretes |
| 12 | Dependências entre tarefas |
| 13 | API REST |
| 14 | Tratamento de erros |
| 15 | Testes |
| 16 | Instalação e execução |

---

## Status do projeto

O backend possui implementações para autenticação, gerenciamento de projetos e tarefas, recorrência, lembretes, notificações, dependências e histórico.

A suíte completa de testes apresentou resultado positivo na última execução registrada.

---

## Autor

Desenvolvido como projeto de estudo e evolução prática em desenvolvimento backend com Java e Spring Boot.