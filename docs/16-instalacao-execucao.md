# 16. Instalação e execução

Este documento apresenta os requisitos, as configurações necessárias e os procedimentos para instalar, configurar, executar e testar o backend do Fluxora em ambiente local.

## 1. Pré-requisitos

Antes de iniciar, é necessário ter os seguintes componentes instalados:

| Ferramenta | Versão | Finalidade |
|---|---|---|
| Java JDK | 21 | Executar a aplicação |
| PostgreSQL | Compatível com o driver utilizado | Banco de dados |
| Maven | Não precisa de instalação separada | Gerenciamento do projeto |
| Git | Versão recente | Controle de versão |

O projeto inclui o Maven Wrapper, permitindo executar os comandos Maven sem instalar o Maven manualmente.

### 1.1. Verificar as instalações

No PowerShell, execute:

```powershell
java -version
```

```powershell
psql --version
```

```powershell
git --version
```

O Java deve apresentar a versão 21.

## 2. Obter o projeto

Clone o repositório:

```powershell
git clone <URL_DO_REPOSITORIO>
```

Entre na pasta do projeto:

```powershell
cd fluxora
```

A estrutura principal do projeto é:

```text
fluxora/
├── .mvn/
├── docs/
├── src/
│   ├── main/
│   │   ├── java/
│   │   └── resources/
│   └── test/
├── .gitignore
├── mvnw
├── mvnw.cmd
└── pom.xml
```

O arquivo `pom.xml` contém as dependências, configurações do Maven e informações de compilação.

## 3. Configurar o PostgreSQL

O Fluxora utiliza PostgreSQL como banco de dados.

A configuração atual da aplicação aponta para:

```text
Host: localhost
Porta: 5432
Banco: fluxora
Usuário: postgres
```

### 3.1. Criar o banco de dados

Certifique-se de que o serviço PostgreSQL esteja iniciado.

Abra o terminal e conecte-se ao PostgreSQL:

```powershell
psql -U postgres
```

Depois, execute:

```sql
CREATE DATABASE fluxora;
```

Para verificar se o banco foi criado:

```sql
\l
```

Saia do terminal do PostgreSQL:

```sql
\q
```

O banco deve estar vazio antes da primeira inicialização da aplicação. O Flyway será responsável por criar e atualizar sua estrutura.

## 4. Configurar as variáveis de ambiente

O Fluxora utiliza variáveis de ambiente para evitar que informações sensíveis fiquem diretamente no código-fonte.

Atualmente, são necessárias duas variáveis:

| Variável | Finalidade |
|---|---|
| `POSTGRES_PASSWORD` | Senha do usuário PostgreSQL configurado na aplicação |
| `JWT_SECRET` | Chave secreta utilizada na assinatura dos tokens JWT |

### 4.1. Configurar a senha do PostgreSQL

No PowerShell:

```powershell
$env:POSTGRES_PASSWORD = "SUA_SENHA_DO_POSTGRES"
```

O valor precisa corresponder à senha do usuário `postgres` configurado no banco.

### 4.2. Gerar e configurar a chave JWT

A aplicação utiliza uma chave Base64 para assinar os tokens JWT.

É possível gerar uma chave aleatória com 32 bytes utilizando o PowerShell:

```powershell
$bytes = [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

A chave deve ser mantida em segurança e não deve ser compartilhada ou versionada no Git.

**Importante:** os comandos `$env:` configuram as variáveis somente para a sessão atual do PowerShell. Se o terminal for fechado, será necessário configurá-las novamente.

## 5. Configurações da aplicação

As configurações principais estão em:

```text
src/main/resources/application.properties
```

Configuração atual:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/fluxora
spring.datasource.username=postgres
spring.datasource.password=${POSTGRES_PASSWORD}
spring.datasource.driver-class-name=org.postgresql.Driver

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=true

spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration

jwt.secret=${JWT_SECRET}
jwt.expiration-ms=86400000

logging.level.org.springframework.security=DEBUG
```

### 5.1. Banco de dados

A aplicação utiliza:

- PostgreSQL como banco de dados.
- Spring Data JPA para persistência.
- Hibernate como implementação JPA.
- Flyway para controle de versões do esquema.

A propriedade:

```properties
spring.jpa.hibernate.ddl-auto=validate
```

indica que o Hibernate verifica se o esquema do banco é compatível com as entidades, mas não cria ou modifica tabelas automaticamente.

As alterações estruturais são controladas pelas migrations do Flyway.

### 5.2. JWT

A configuração:

```properties
jwt.expiration-ms=86400000
```

define a validade dos tokens em milissegundos.

O valor atual corresponde a 24 horas.

### 5.3. Agendamento de tarefas

A classe principal da aplicação possui:

```java
@EnableScheduling
```

Isso habilita a execução dos processos agendados, incluindo o processamento automático de lembretes.

O agendador de lembretes utiliza, por padrão, a seguinte expressão:

```text
0 * * * * *
```

Assim, a verificação de lembretes pendentes ocorre a cada minuto.

## 6. Migrations do banco de dados

As migrations estão localizadas em:

```text
src/main/resources/db/migration/
```

O projeto possui 16 migrations, responsáveis pela evolução do esquema do banco.

| Migration | Descrição |
|---|---|
| V1 | Criação inicial do esquema |
| V2 | Adição do status CANCELED às tarefas |
| V3 | Criação dos membros dos projetos |
| V4 | Adição de atribuição e criador às tarefas |
| V5 | Criação do histórico de tarefas |
| V6 | Criação dos comentários das tarefas |
| V7 | Preservação do histórico após exclusão de tarefas |
| V8 | Adição do projeto ao histórico de tarefas |
| V9 | Adição de subtarefas |
| V10 | Criação das séries de recorrência |
| V11 | Adição do controle de geração da próxima ocorrência |
| V12 | Criação do histórico das séries de recorrência |
| V13 | Criação dos lembretes e notificações |
| V14 | Adição dos lembretes às séries de recorrência |
| V15 | Criação das dependências entre tarefas |
| V16 | Permissão de notificações sem lembrete associado |

### 6.1. Execução automática

Não é necessário executar as migrations manualmente.

A configuração:

```properties
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
```

faz com que o Flyway procure e execute as migrations durante a inicialização da aplicação.

O Flyway também registra as migrations executadas na tabela:

```text
flyway_schema_history
```

Isso permite controlar quais versões já foram aplicadas ao banco.

**Importante:** não renomeie ou altere migrations que já foram executadas em ambientes compartilhados. Para mudanças posteriores, crie uma nova migration.

## 7. Executar a aplicação

Depois de configurar o PostgreSQL e as variáveis de ambiente, entre na raiz do projeto.

### 7.1. Executar pelo Maven Wrapper

No PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

O Maven Wrapper fará o gerenciamento necessário das dependências e iniciará a aplicação.

Durante a inicialização, o Spring Boot:

1. Carrega as configurações.
2. Estabelece conexão com o PostgreSQL.
3. Executa as migrations pendentes do Flyway.
4. Valida o esquema com o Hibernate.
5. Inicializa os componentes do Spring.
6. Habilita os processos agendados.
7. Inicia o servidor HTTP.

A porta padrão do Spring Boot é `8080`, pois não existe uma configuração de porta diferente no `application.properties` apresentado.

### 7.2. Verificar se a aplicação iniciou

O endpoint de saúde é:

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

Se a resposta for recebida corretamente, a aplicação está em execução.

## 8. Compilar e gerar o JAR

Para compilar o projeto e executar os testes:

```powershell
.\mvnw.cmd clean package
```

Se o processo terminar com sucesso, o Maven gerará o arquivo JAR em:

```text
target/fluxora-0.0.1-SNAPSHOT.jar
```

Para executar o JAR:

```powershell
java -jar target/fluxora-0.0.1-SNAPSHOT.jar
```

As variáveis de ambiente `POSTGRES_PASSWORD` e `JWT_SECRET` também precisam estar configuradas no terminal utilizado para executar o JAR.

## 9. Executar os testes

O projeto possui testes unitários, testes de integração, testes de controladores, testes de repositórios e testes relacionados à segurança.

Para executar toda a suíte:

```powershell
.\mvnw.cmd test
```

Para executar apenas uma classe:

```powershell
.\mvnw.cmd -Dtest=TaskServiceTest test
```

Para executar mais de uma classe:

```powershell
.\mvnw.cmd -Dtest=TaskServiceTest,TaskDependencyServiceTest test
```

Os relatórios do Maven Surefire ficam, por padrão, em:

```text
target/surefire-reports/
```

### 9.1. Testes de integração

O projeto utiliza Testcontainers para testes com PostgreSQL em contêineres.

Para executar os testes que dependem dessa infraestrutura, é necessário ter um ambiente Docker funcional.

Os testes que carregam o contexto completo da aplicação também podem depender das configurações de banco de dados utilizadas pelo ambiente de testes.

### 9.2. Resultado da última execução completa

Em 16 de dezembro de 2026, foi executada a suíte completa de testes com o seguinte resultado:

| Indicador | Resultado |
|---|---:|
| Testes executados | 1.199 |
| Falhas | 0 |
| Erros | 0 |
| Ignorados | 0 |
| Resultado | BUILD SUCCESS |

O tempo aproximado de execução foi de 2 minutos e 34 segundos.

Esse resultado representa a execução realizada naquela data. A quantidade de testes pode mudar conforme novas funcionalidades e testes forem adicionados.

## 10. Encerrar a aplicação

Quando iniciada pelo Maven Wrapper ou diretamente pelo JAR no terminal, a aplicação pode ser encerrada utilizando:

```text
Ctrl + C
```

Isso interrompe o servidor Spring Boot.

O banco PostgreSQL permanece ativo independentemente do encerramento da aplicação.

## 11. Problemas comuns

### 11.1. Variável POSTGRES_PASSWORD não definida

**Possível causa:** a variável de ambiente não foi configurada na sessão atual.

**Solução:**

```powershell
$env:POSTGRES_PASSWORD = "SUA_SENHA_DO_POSTGRES"
```

### 11.2. Variável JWT_SECRET não definida

**Possível causa:** a chave JWT não foi configurada.

**Solução:**

```powershell
$bytes = [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

### 11.3. Falha na conexão com PostgreSQL

**Possíveis causas:**

- Serviço PostgreSQL parado.
- Banco `fluxora` inexistente.
- Senha incorreta.
- Porta diferente da configurada.
- PostgreSQL indisponível em `localhost`.

**Solução:** verificar o serviço, as credenciais e a existência do banco.

### 11.4. Falha na execução das migrations

**Possíveis causas:**

- Migration inválida.
- Banco em estado incompatível com a versão esperada.
- Histórico de migrations inconsistente.
- Permissões insuficientes no banco.

**Solução:** verificar o erro apresentado no console e consultar a tabela `flyway_schema_history`.

### 11.5. Falha na validação do Hibernate

**Possível causa:** a estrutura do banco não corresponde às entidades JPA.

Como o projeto utiliza:

```properties
spring.jpa.hibernate.ddl-auto=validate
```

o Hibernate não corrige automaticamente diferenças no esquema.

**Solução:** identificar a diferença e corrigir a estrutura por meio de uma nova migration.

### 11.6. Testes de integração falhando

**Possíveis causas:**

- Docker não está iniciado.
- Testcontainers não consegue acessar o Docker.
- Banco de dados indisponível.
- Variáveis ou configurações de teste ausentes.

**Solução:** verificar o ambiente de execução e os detalhes apresentados nos relatórios do Maven.

## 12. Considerações para produção

A configuração apresentada é voltada principalmente ao desenvolvimento local.

Antes de disponibilizar a aplicação em produção, alguns pontos devem ser revisados:

- Utilizar credenciais próprias para o banco de dados, evitando o usuário padrão `postgres`.
- Armazenar senhas e chaves JWT em um gerenciador seguro de segredos.
- Não versionar arquivos com credenciais.
- Revisar os níveis de log, especialmente `logging.level.org.springframework.security=DEBUG`.
- Avaliar se `spring.jpa.show-sql=true` deve permanecer habilitado.
- Configurar corretamente o ambiente de banco de dados.
- Definir estratégias de backup e recuperação.
- Monitorar a execução dos processos agendados.
- Utilizar HTTPS para proteger a comunicação.
- Revisar as configurações de segurança antes da publicação.

## 13. Resumo da inicialização

Para executar o Fluxora em um ambiente local já preparado:

**1. Configurar a senha do PostgreSQL:**

```powershell
$env:POSTGRES_PASSWORD = "SUA_SENHA_DO_POSTGRES"
```

**2. Gerar a chave JWT:**

```powershell
$bytes = [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

**3. Iniciar a aplicação:**

```powershell
.\mvnw.cmd spring-boot:run
```

**4. Verificar a saúde da aplicação:**

```text
http://localhost:8080/api/health
```

Com esses passos, o backend do Fluxora estará disponível para receber requisições HTTP.