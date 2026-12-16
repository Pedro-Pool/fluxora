# 2. Tecnologias e ferramentas

## 2.1. Linguagem de programação

**Java 21**

O backend do Fluxora é desenvolvido utilizando Java 21, aproveitando os recursos da linguagem para implementar as regras de negócio, estruturar os componentes e garantir a organização do código.

## 2.2. Framework principal

**Spring Boot 3.5.16**

O Spring Boot é utilizado como base para o desenvolvimento da aplicação backend.

Ele facilita a configuração e integração dos componentes necessários para disponibilizar a API REST, gerenciar dependências, configurar segurança e realizar operações de persistência.

## 2.3. Desenvolvimento da API

**Spring Web**

Responsável pela construção dos endpoints REST, recebimento de requisições HTTP e envio de respostas ao cliente.

**Spring Data JPA**

Utilizado para implementar a camada de persistência, permitindo operações com entidades e consultas ao banco de dados por meio de repositories.

**Hibernate**

Provedor JPA utilizado para realizar o mapeamento objeto-relacional entre as entidades Java e as tabelas do PostgreSQL.

## 2.4. Banco de dados

**PostgreSQL**

O PostgreSQL é utilizado como sistema gerenciador de banco de dados relacional.

Ele armazena as informações relacionadas a usuários, projetos, tarefas, membros, históricos, recorrências, lembretes, notificações e dependências.

## 2.5. Gerenciamento de migrations

**Flyway**

O Flyway gerencia a evolução do esquema do banco de dados por meio de migrations SQL versionadas.

As migrations estão localizadas em:

`src/main/resources/db/migration`

O projeto possui atualmente 16 migrations, identificadas de V1 até V16.

O Flyway é responsável por aplicar as alterações estruturais do banco de maneira controlada e versionada.

## 2.6. Segurança e autenticação

**Spring Security**

Responsável pela implementação dos mecanismos de segurança da aplicação, incluindo autenticação e proteção dos endpoints.

**JSON Web Token (JWT)**

A autenticação utiliza tokens JWT para identificar os usuários nas requisições autenticadas.

A biblioteca JJWT, versão 0.12.6, é utilizada para trabalhar com a geração e validação dos tokens.

A validade configurada para os tokens é de 86.400.000 milissegundos, equivalente a 24 horas.

## 2.7. Validação de dados

**Spring Boot Starter Validation**

Utilizado para implementar validações de entrada, garantindo que os dados recebidos pela API respeitem as restrições definidas pela aplicação.

## 2.8. Testes

**Spring Boot Starter Test**

Fornece as ferramentas utilizadas na implementação dos testes automatizados, incluindo JUnit e Mockito.

**Spring Security Test**

Disponibiliza recursos para testar os mecanismos de segurança e autenticação.

**Testcontainers**

Utilizado para executar testes de integração com instâncias reais do PostgreSQL em containers Docker.

O projeto utiliza Testcontainers na versão 1.21.4, incluindo os módulos PostgreSQL e JUnit Jupiter.

## 2.9. Gerenciamento de dependências e build

**Apache Maven**

O Maven é utilizado para gerenciar as dependências, configurar o processo de build e executar os testes automatizados.

As dependências e configurações do projeto estão declaradas no arquivo `pom.xml`.

## 2.10. Configurações da aplicação

As principais configurações estão definidas em:

`src/main/resources/application.properties`

### Banco de dados

- Banco: PostgreSQL.
- Banco utilizado localmente: `fluxora`.
- Driver: `org.postgresql.Driver`.
- Usuário configurado: `postgres`.
- Senha fornecida por variável de ambiente: `POSTGRES_PASSWORD`.

### JPA e Hibernate

A propriedade `spring.jpa.hibernate.ddl-auto` está configurada como `validate`.

Isso significa que o Hibernate valida a compatibilidade entre as entidades e o esquema existente no banco, sem criar ou alterar automaticamente as tabelas.

A propriedade `spring.jpa.show-sql` está habilitada para exibir as consultas SQL executadas pelo Hibernate.

### Flyway

O Flyway está habilitado e utiliza o diretório:

`classpath:db/migration`

### JWT

As configurações de autenticação incluem:

- Chave secreta fornecida pela variável de ambiente `JWT_SECRET`.
- Tempo de expiração de 24 horas.

### Logging

O nível de logging do Spring Security está configurado como `DEBUG`.

Essa configuração permite obter informações detalhadas durante a análise e depuração dos mecanismos de segurança.

Em ambientes de produção, recomenda-se revisar os níveis de logging para evitar exposição desnecessária de informações internas.

## 2.11. Resumo das tecnologias

| Tecnologia | Utilização |
|---|---|
| Java 21 | Linguagem de programação |
| Spring Boot 3.5.16 | Framework principal |
| Spring Web | API REST |
| Spring Data JPA | Persistência |
| Hibernate | ORM |
| PostgreSQL | Banco de dados |
| Flyway | Versionamento do banco |
| Spring Security | Segurança |
| JJWT 0.12.6 | Autenticação JWT |
| Bean Validation | Validação de dados |
| JUnit | Testes automatizados |
| Mockito | Testes com mocks e spies |
| Testcontainers 1.21.4 | Testes de integração |
| Maven | Build e dependências |