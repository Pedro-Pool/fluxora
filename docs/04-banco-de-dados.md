# 04. Banco de Dados

## 1. Visão geral

O Fluxora utiliza PostgreSQL como sistema gerenciador de banco de dados e Spring Data JPA com Hibernate para o mapeamento objeto-relacional.

O banco de dados armazena informações relacionadas a:

- Usuários;
- Projetos;
- Participantes dos projetos;
- Categorias;
- Tarefas e subtarefas;
- Comentários;
- Histórico de alterações;
- Séries de recorrência;
- Lembretes;
- Notificações;
- Dependências entre tarefas.

A estrutura do banco é gerenciada pelo Flyway, responsável por aplicar as migrations de forma versionada e controlada.

Atualmente, o projeto possui 16 migrations, identificadas de V1 até V16.

O Hibernate utiliza a configuração `ddl-auto=validate`, portanto verifica se o esquema existente é compatível com os mapeamentos JPA, sem criar ou modificar automaticamente as tabelas.

---

## 2. Tecnologias utilizadas

| Tecnologia | Responsabilidade |
|---|---|
| PostgreSQL | Armazenamento dos dados |
| Spring Data JPA | Abstração de persistência |
| Hibernate | Implementação do mapeamento objeto-relacional |
| Flyway | Controle de versão e evolução do esquema |
| Jakarta Persistence | Anotações de mapeamento das entidades |

### Configuração

As principais propriedades relacionadas ao banco estão definidas em `application.properties`:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/fluxora
spring.datasource.username=postgres
spring.datasource.password=${POSTGRES_PASSWORD}
spring.datasource.driver-class-name=org.postgresql.Driver

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=true

spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
```

A senha do banco é obtida por variável de ambiente.

### Estratégia de inicialização

O funcionamento segue esta sequência:

1. A aplicação estabelece conexão com o PostgreSQL.
2. O Flyway verifica as migrations já executadas.
3. As migrations pendentes são aplicadas.
4. O Hibernate valida o mapeamento das entidades em relação ao esquema existente.
5. A aplicação continua sua inicialização.

Essa estratégia mantém a evolução do banco explícita e versionada.

---

## 3. Visão geral das tabelas

O banco de dados possui 15 tabelas principais e auxiliares.

| Tabela | Responsabilidade |
|---|---|
| `users` | Armazenar usuários |
| `projects` | Armazenar projetos |
| `project_members` | Associar usuários aos projetos |
| `categories` | Armazenar categorias dos usuários |
| `tasks` | Armazenar tarefas e subtarefas |
| `task_categories` | Associar tarefas às categorias |
| `task_history` | Registrar alterações nas tarefas |
| `task_comments` | Armazenar comentários das tarefas |
| `recurrence_series` | Armazenar configurações de recorrência |
| `recurrence_series_week_days` | Armazenar dias selecionados para recorrências semanais |
| `recurrence_series_reminder_types` | Armazenar tipos de lembrete das séries |
| `recurrence_series_history` | Registrar alterações nas séries de recorrência |
| `task_reminders` | Armazenar lembretes agendados |
| `notifications` | Armazenar notificações dos usuários |
| `task_dependencies` | Registrar dependências entre tarefas |

---

## 4. Estrutura das entidades

### 4.1. Users

Tabela: `users`

Armazena os dados dos usuários cadastrados no Fluxora.

Principais campos:

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `name` | VARCHAR(100) | NOT NULL |
| `email` | VARCHAR(254) | NOT NULL, UNIQUE |
| `password_hash` | VARCHAR(60) | NOT NULL |
| `create_at` | TIMESTAMP | NOT NULL |
| `timezone` | VARCHAR(64) | NOT NULL, DEFAULT America/Sao_Paulo |

O endereço de e-mail possui uma restrição de unicidade no banco.

O campo `password_hash` armazena a representação criptográfica da senha, não a senha original.

O campo `timezone` identifica o fuso horário utilizado pelo usuário.

### 4.2. Projects

Tabela: `projects`

Armazena os projetos criados pelos usuários.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `name` | VARCHAR(100) | NOT NULL |
| `description` | VARCHAR(1000) | Opcional |
| `user_id` | BIGINT | NOT NULL, Foreign Key |
| `created_at` | TIMESTAMP | NOT NULL |

Relacionamento:

- Cada projeto pertence a um usuário.
- Um usuário pode possuir vários projetos.

A coluna `user_id` referencia `users(id)`.

### 4.3. Project Members

Tabela: `project_members`

Representa os participantes de cada projeto.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `project_id` | BIGINT | NOT NULL, Foreign Key |
| `user_id` | BIGINT | NOT NULL, Foreign Key |
| `role` | VARCHAR(20) | NOT NULL |
| `joined_at` | TIMESTAMP | NOT NULL |

Papéis permitidos:

- `OWNER`
- `ADMIN`
- `MEMBER`

Existe uma restrição UNIQUE sobre:

```sql
UNIQUE (project_id, user_id)
```

Isso impede que o mesmo usuário seja associado duas vezes ao mesmo projeto.

Na migration V3, os proprietários dos projetos existentes foram automaticamente cadastrados como membros com papel `OWNER`.

### 4.4. Categories

Tabela: `categories`

Armazena categorias pertencentes aos usuários.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `name` | VARCHAR(50) | NOT NULL |
| `user_id` | BIGINT | NOT NULL, Foreign Key |

Existe uma restrição de unicidade:

```sql
UNIQUE (user_id, name)
```

Isso permite que usuários diferentes tenham categorias com o mesmo nome, mas impede nomes duplicados para um mesmo usuário.

### 4.5. Tasks

Tabela: `tasks`

É uma das principais tabelas do sistema, responsável pelo armazenamento das tarefas.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `title` | VARCHAR(150) | NOT NULL |
| `description` | VARCHAR(1000) | Opcional |
| `status` | VARCHAR(20) | NOT NULL |
| `priority` | VARCHAR(20) | NOT NULL |
| `project_id` | BIGINT | NOT NULL, Foreign Key |
| `assignee_id` | BIGINT | Opcional, Foreign Key |
| `created_by_id` | BIGINT | NOT NULL, Foreign Key |
| `parent_task_id` | BIGINT | Opcional, Foreign Key autorreferenciada |
| `due_date` | DATE | Opcional |
| `due_time` | TIME | Opcional |
| `created_at` | TIMESTAMP | NOT NULL |
| `update_at` | TIMESTAMP | NOT NULL |
| `completed_at` | TIMESTAMP | Opcional |
| `recurrence_series_id` | BIGINT | Opcional, Foreign Key |
| `recurrence_sequence` | INTEGER | Opcional |
| `next_occurrence_generated` | BOOLEAN | NOT NULL, DEFAULT FALSE |
| `timezone` | VARCHAR(64) | NOT NULL, DEFAULT America/Sao_Paulo |

#### Status permitidos

A restrição CHECK da tabela permite:

- `TODO`
- `IN_PROGRESS`
- `DONE`
- `CANCELED`

#### Prioridades permitidas

- `LOW`
- `MEDIUM`
- `HIGH`

#### Relacionamentos

Uma tarefa está associada obrigatoriamente a:

- Um projeto;
- Um usuário criador.

Também pode possuir:

- Um usuário responsável;
- Uma tarefa principal;
- Uma série de recorrência;
- Várias categorias.

#### Subtarefas

O campo `parent_task_id` estabelece um relacionamento autorreferenciado na própria tabela `tasks`.

Uma tarefa pode possuir subtarefas, permitindo organizar atividades em estruturas hierárquicas.

O banco possui uma restrição que impede que uma tarefa seja sua própria tarefa principal:

```sql
CHECK (
    parent_task_id IS NULL
    OR parent_task_id <> id
)
```

A chave estrangeira utiliza `ON DELETE CASCADE`.

Assim, a exclusão de uma tarefa principal também exclui suas subtarefas diretamente relacionadas.

#### Recorrência

Os campos `recurrence_series_id` e `recurrence_sequence` associam uma tarefa a uma série de recorrência e identificam sua posição na sequência.

O banco exige que:

- Ambos sejam nulos quando a tarefa não pertence a uma série.
- A sequência seja positiva quando existe uma série associada.

Existe também um índice único sobre:

```sql
(recurrence_series_id, recurrence_sequence)
```

Esse índice impede a repetição de uma mesma sequência dentro de uma série.

O campo `next_occurrence_generated` controla se a próxima ocorrência já foi gerada.

### 4.6. Task Categories

Tabela: `task_categories`

Tabela auxiliar responsável pelo relacionamento muitos-para-muitos entre tarefas e categorias.

| Campo | Tipo | Restrições |
|---|---|---|
| `task_id` | BIGINT | NOT NULL, Foreign Key |
| `category_id` | BIGINT | NOT NULL, Foreign Key |

A chave primária é composta:

```sql
PRIMARY KEY (task_id, category_id)
```

Uma tarefa pode possuir várias categorias, e uma categoria pode estar associada a várias tarefas.

### 4.7. Task Comments

Tabela: `task_comments`

Armazena os comentários associados às tarefas.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `task_id` | BIGINT | NOT NULL, Foreign Key |
| `user_id` | BIGINT | NOT NULL, Foreign Key |
| `content` | VARCHAR(5000) | NOT NULL |
| `created_at` | TIMESTAMP | NOT NULL |
| `updated_at` | TIMESTAMP | NOT NULL |

Relacionamentos:

- Cada comentário pertence a uma tarefa.
- Cada comentário possui um usuário autor.

A chave estrangeira de `task_id` utiliza `ON DELETE CASCADE`.

Portanto, a exclusão de uma tarefa também remove seus comentários.

### 4.8. Task History

Tabela: `task_history`

Armazena registros históricos das alterações realizadas nas tarefas.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `task_id` | BIGINT | Opcional, Foreign Key |
| `project_id` | BIGINT | NOT NULL, Foreign Key |
| `user_id` | BIGINT | NOT NULL, Foreign Key |
| `action` | VARCHAR(20) | NOT NULL |
| `field_name` | VARCHAR(100) | Opcional |
| `old_value` | TEXT | Opcional |
| `new_value` | TEXT | Opcional |
| `created_at` | TIMESTAMP | NOT NULL |

Ações registradas:

- `CREATED`
- `UPDATED`
- `COMPLETED`
- `REOPENED`
- `CANCELED`
- `ASSIGNED`
- `DELETED`

O campo `task_id` é opcional para permitir a preservação do histórico após a exclusão da tarefa.

Quando uma tarefa é excluída, a chave estrangeira utiliza:

```sql
ON DELETE SET NULL
```

Assim, o registro histórico permanece no banco, mas perde a referência direta à tarefa.

O campo `project_id` mantém a associação do histórico ao projeto.

A chave estrangeira do projeto utiliza `ON DELETE CASCADE`.

Os índices criados são:

- `idx_tak_history_task_id`
- `idx_task_history_user_id`
- `idx_task_history_created_at`

### 4.9. Recurrence Series

Tabela: `recurrence_series`

Armazena as configurações das séries de recorrência.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `project_id` | BIGINT | NOT NULL, Foreign Key |
| `created_by_id` | BIGINT | NOT NULL, Foreign Key |
| `frequency` | VARCHAR(10) | NOT NULL |
| `interval_value` | INTEGER | NOT NULL |
| `start_date` | DATE | NOT NULL |
| `start_time` | TIME | Opcional |
| `timezone` | VARCHAR(64) | NOT NULL |
| `end_type` | VARCHAR(25) | NOT NULL |
| `end_date` | DATE | Opcional |
| `max_occurrences` | INTEGER | Opcional |
| `occurrences_created` | INTEGER | NOT NULL, DEFAULT 1 |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT ACTIVE |
| `created_at` | TIMESTAMP | NOT NULL |
| `updated_at` | TIMESTAMP | NOT NULL |

#### Frequências permitidas

- `DAILY`
- `WEEKLY`
- `MONTHLY`

#### Tipos de encerramento

- `NEVER`
- `AFTER_OCCURRENCES`
- `ON_DATE`

#### Status

- `ACTIVE`
- `CANCELED`
- `ENDED`

#### Restrições

O banco garante:

- Intervalo maior que zero.
- Quantidade de ocorrências criadas maior que zero.
- Frequência dentro dos valores permitidos.
- Status dentro dos valores permitidos.
- Tipo de encerramento válido.
- Compatibilidade entre tipo de encerramento, data final e quantidade máxima de ocorrências.

Relacionamentos:

- Cada série pertence a um projeto.
- Cada série possui um usuário criador.
- Uma série pode originar várias tarefas.

#### Comportamento na exclusão

A associação com projetos utiliza `ON DELETE CASCADE`.

A associação com o usuário criador utiliza `ON DELETE RESTRICT`.

A associação entre tarefas e séries utiliza `ON DELETE RESTRICT`.

Isso impede a exclusão de uma série enquanto existirem tarefas referenciando-a.

### 4.10. Recurrence Series Week Days

Tabela: `recurrence_series_week_days`

Armazena os dias da semana selecionados para séries com frequência semanal.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `recurrence_series_id` | BIGINT | NOT NULL, Foreign Key |
| `week_day` | VARCHAR(10) | NOT NULL |

Dias permitidos:

- `MONDAY`
- `TUESDAY`
- `WEDNESDAY`
- `THURSDAY`
- `FRIDAY`
- `SATURDAY`
- `SUNDAY`

Existe uma restrição UNIQUE sobre:

```sql
UNIQUE (recurrence_series_id, week_day)
```

A exclusão da série remove seus dias associados por meio de `ON DELETE CASCADE`.

### 4.11. Recurrence Series Reminder Types

Tabela: `recurrence_series_reminder_types`

Armazena os tipos de lembrete configurados para cada série de recorrência.

| Campo | Tipo | Restrições |
|---|---|---|
| `recurrence_series_id` | BIGINT | NOT NULL, Foreign Key |
| `reminder_type` | VARCHAR(30) | NOT NULL |

A chave primária é composta:

```sql
PRIMARY KEY (recurrence_series_id, reminder_type)
```

Os tipos permitidos são:

- `AT_DUE_TIME`
- `15_MINUTES`
- `30_MINUTES`
- `1_HOUR`
- `2_HOURS`
- `1_DAY`
- `2_DAYS`
- `1_WEEK`

Essa tabela foi introduzida na migration V14.

### 4.12. Recurrence Series History

Tabela: `recurrence_series_history`

Registra alterações nas configurações das séries de recorrência.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `recurrence_series_id` | BIGINT | NOT NULL, Foreign Key |
| `project_id` | BIGINT | NOT NULL, Foreign Key |
| `user_id` | BIGINT | NOT NULL, Foreign Key |
| `field_name` | VARCHAR(100) | NOT NULL |
| `old_value` | TEXT | Opcional |
| `new_value` | TEXT | Opcional |
| `created_at` | TIMESTAMP | NOT NULL |

Os índices criados são:

- `idx_recurrence_series_history_series_id`
- `idx_recurrence_series_history_project_id`

Diferentemente do histórico de tarefas, as chaves estrangeiras dessa tabela não possuem ações explícitas de exclusão em cascata.

No PostgreSQL, isso significa que registros históricos referenciados impedem a exclusão dos respectivos registros relacionados, enquanto não forem removidos.

### 4.13. Task Reminders

Tabela: `task_reminders`

Armazena os lembretes programados para as tarefas.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `task_id` | BIGINT | NOT NULL |
| `user_id` | BIGINT | NOT NULL, Foreign Key |
| `reminder_type` | VARCHAR(30) | NOT NULL |
| `send_at` | TIMESTAMP WITH TIME ZONE | NOT NULL |
| `status` | VARCHAR(20) | NOT NULL, DEFAULT PENDING |
| `created_at` | TIMESTAMP WITH TIME ZONE | NOT NULL |
| `sent_at` | TIMESTAMP WITH TIME ZONE | Opcional |

Tipos de lembrete:

- `AT_DUE_TIME`
- `15_MINUTES`
- `30_MINUTES`
- `1_HOUR`
- `2_HOURS`
- `1_DAY`
- `2_DAYS`
- `1_WEEK`

Status:

- `PENDING`
- `SENT`
- `CANCELED`

A migration V13 criou inicialmente uma restrição UNIQUE sobre `(task_id, reminder_type)`.

Na V14, essa restrição foi substituída por um índice único parcial:

```sql
CREATE UNIQUE INDEX uk_task_reminders_active_type
ON public.task_reminders(task_id, reminder_type)
WHERE status <> 'CANCELED';
```

Assim, uma tarefa pode possuir vários registros históricos do mesmo tipo de lembrete, desde que os anteriores estejam cancelados.

Índices:

- `idx_task_reminders_status_send_at`
- `idx_task_reminders_user_id`
- `idx_task_reminders_task_id`

**Observação sobre integridade referencial:** a entidade JPA possui um relacionamento obrigatório com `Task`, mas as migrations apresentadas não criam uma chave estrangeira para `task_reminders.task_id`. Portanto, essa associação está representada no mapeamento JPA, mas não é garantida por uma FK no esquema SQL atual.

### 4.14. Notifications

Tabela: `notifications`

Armazena notificações destinadas aos usuários.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `reminder_id` | BIGINT | Opcional, Foreign Key |
| `user_id` | BIGINT | NOT NULL, Foreign Key |
| `task_id` | BIGINT | NOT NULL |
| `title` | VARCHAR(150) | NOT NULL |
| `message` | VARCHAR(500) | NOT NULL |
| `created_at` | TIMESTAMP WITH TIME ZONE | NOT NULL |
| `read_at` | TIMESTAMP WITH TIME ZONE | Opcional |

O campo `reminder_id` começou como obrigatório na V13 e passou a ser opcional na V16.

Isso permite que notificações sejam criadas com ou sem associação a um lembrete.

O banco possui uma restrição UNIQUE sobre:

```sql
UNIQUE (reminder_id, user_id)
```

Índices:

- `idx_notifications_user_created`
- `idx_notifications_user_read`

O campo `task_id` é armazenado diretamente como BIGINT, sem relacionamento JPA com a entidade `Task` e sem chave estrangeira declarada nas migrations.

### 4.15. Task Dependencies

Tabela: `task_dependencies`

Armazena as dependências existentes entre tarefas.

| Campo | Tipo | Restrições |
|---|---|---|
| `id` | BIGINT | Primary Key |
| `task_id` | BIGINT | NOT NULL, Foreign Key |
| `depends_on_task_id` | BIGINT | NOT NULL, Foreign Key |
| `created_at` | TIMESTAMP | NOT NULL |

A tabela possui duas associações com `tasks`:

- `task_id`: tarefa que possui uma dependência.
- `depends_on_task_id`: tarefa da qual depende.

#### Restrições

Uma tarefa não pode depender de si mesma:

```sql
CHECK (task_id <> depends_on_task_id)
```

Uma mesma dependência não pode ser cadastrada duas vezes:

```sql
UNIQUE (task_id, depends_on_task_id)
```

As duas chaves estrangeiras utilizam `ON DELETE CASCADE`.

Assim, a exclusão de qualquer uma das tarefas envolvidas remove o respectivo registro de dependência.

Índices:

- `idx_task_dependencies_task_id`
- `idx_task_dependencies_depends_on_task_id`

A prevenção de ciclos entre dependências é realizada pela lógica da aplicação, não por uma restrição declarada nessa migration.

---

## 5. Relacionamentos entre as tabelas

Os principais relacionamentos do banco podem ser resumidos da seguinte maneira:

### Usuários e projetos

- Um usuário pode possuir vários projetos.
- Cada projeto possui um usuário proprietário.
- Um projeto pode possuir vários membros.
- Um usuário pode participar de vários projetos.

### Projetos e tarefas

- Um projeto pode possuir várias tarefas.
- Cada tarefa pertence a um projeto.
- Cada tarefa possui um usuário criador.
- Uma tarefa pode possuir um usuário responsável.

### Tarefas e categorias

- Uma tarefa pode possuir várias categorias.
- Uma categoria pode estar associada a várias tarefas.
- A tabela intermediária é `task_categories`.

### Tarefas e subtarefas

- Uma tarefa pode possuir subtarefas.
- Uma subtarefa possui uma tarefa principal.
- O relacionamento é implementado pela própria tabela `tasks`.

### Tarefas e recorrências

- Uma série pode originar várias tarefas.
- Cada tarefa recorrente pode estar associada a uma série.
- A sequência identifica a posição da tarefa dentro da série.

### Tarefas e dependências

- Uma tarefa pode depender de várias outras tarefas.
- Uma tarefa pode ser dependência de várias outras.
- A tabela intermediária é `task_dependencies`.

### Tarefas e comentários

- Uma tarefa pode possuir vários comentários.
- Cada comentário pertence a um usuário autor.

### Tarefas e históricos

- Uma tarefa pode possuir vários registros históricos.
- Cada registro identifica o usuário responsável pela ação.
- O histórico também está associado ao projeto.

### Lembretes e notificações

- Um lembrete pertence a uma tarefa e a um usuário.
- Uma notificação pertence a um usuário.
- Uma notificação pode possuir um lembrete de origem, mas essa associação é opcional.

---

## 6. Regras de exclusão e integridade referencial

O banco utiliza diferentes comportamentos para preservar a integridade dos relacionamentos.

| Relacionamento | Comportamento |
|---|---|
| Projetos → Usuários | Comportamento padrão do PostgreSQL |
| Categorias → Usuários | Comportamento padrão do PostgreSQL |
| Membros → Projetos | Comportamento padrão do PostgreSQL |
| Membros → Usuários | Comportamento padrão do PostgreSQL |
| Tarefas → Projetos | Comportamento padrão do PostgreSQL |
| Tarefas → Usuários responsáveis | Comportamento padrão do PostgreSQL |
| Tarefas → Usuários criadores | Comportamento padrão do PostgreSQL |
| Comentários → Tarefas | CASCADE |
| Comentários → Usuários | Comportamento padrão do PostgreSQL |
| Histórico de tarefas → Tarefas | SET NULL |
| Histórico de tarefas → Projetos | CASCADE |
| Subtarefas → Tarefas principais | CASCADE |
| Séries → Projetos | CASCADE |
| Séries → Usuários criadores | RESTRICT |
| Tarefas → Séries | RESTRICT |
| Dias da semana → Séries | CASCADE |
| Histórico de recorrência → Séries | Comportamento padrão do PostgreSQL |
| Histórico de recorrência → Projetos | Comportamento padrão do PostgreSQL |
| Histórico de recorrência → Usuários | Comportamento padrão do PostgreSQL |
| Dependências → Tarefas | CASCADE |

Quando uma migration não especifica uma ação `ON DELETE`, o PostgreSQL utiliza seu comportamento padrão, que impede a exclusão de registros referenciados enquanto existirem referências.

**Atenção:** a tabela `task_reminders` não possui FK declarada para `tasks`, e `notifications.task_id` também não possui FK declarada para `tasks`.

Além disso, o histórico de recorrência possui referências sem exclusão em cascata. Portanto, seus registros podem impedir a exclusão de séries ou projetos enquanto permanecerem associados a eles.

---

## 7. Índices e restrições de unicidade

O banco utiliza índices para otimizar consultas e restrições para preservar a consistência dos dados.

### Restrições UNIQUE

| Tabela | Restrição | Finalidade |
|---|---|---|
| `users` | `uk_users_email` | Impedir e-mails duplicados |
| `categories` | `uk_category_name_user` | Impedir categorias duplicadas por usuário |
| `project_members` | `uk_project_member_project_user` | Impedir associação duplicada de membros |
| `task_categories` | Primary Key composta | Impedir associação duplicada entre tarefa e categoria |
| `recurrence_series_week_days` | `uk_recurrence_series_week_day` | Impedir dias duplicados na mesma série |
| `tasks` | `uk_tasks_recurrence_sequence` | Impedir sequências duplicadas na mesma série |
| `recurrence_series_reminder_types` | Primary Key composta | Impedir tipos duplicados na mesma série |
| `task_reminders` | `uk_task_reminders_active_type` | Impedir lembretes não cancelados duplicados por tarefa e tipo |
| `notifications` | `uk_notifications_reminder_user` | Impedir notificações duplicadas por lembrete e usuário |
| `task_dependencies` | `uk_task_dependency` | Impedir dependências duplicadas |

### Índices adicionais

Entre os principais índices criados pelas migrations estão:

- `idx_tasks_assignee_id`
- `idx_tasks_created_by_id`
- `idx_task_comments_task_id`
- `idx_task_comments_user_id`
- `idx_tak_history_task_id`
- `idx_task_history_user_id`
- `idx_task_history_created_at`
- `idx_tasks_parent_task_id`
- `idx_recurrence_series_project_id`
- `idx_recurrence_series_create_by_id`
- `idx_tasks_recurrence_series_id`
- `idx_recurrence_series_history_series_id`
- `idx_recurrence_series_history_project_id`
- `idx_task_reminders_status_send_at`
- `idx_task_reminders_user_id`
- `idx_task_reminders_task_id`
- `idx_notifications_user_created`
- `idx_notifications_user_read`
- `idx_task_dependencies_task_id`
- `idx_task_dependencies_depends_on_task_id`

Os índices favorecem consultas por relacionamentos, usuários, datas, status e associações entre entidades.

---

## 8. Evolução do banco de dados: Flyway

O esquema do banco foi construído progressivamente por meio de 16 migrations.

| Migration | Alteração |
|---|---|
| V1 | Criação inicial de usuários, projetos, categorias, tarefas e associação entre tarefas e categorias |
| V2 | Inclusão do status `CANCELED` nas tarefas |
| V3 | Criação dos membros dos projetos e cadastro automático dos proprietários existentes |
| V4 | Inclusão dos campos de responsável e criador das tarefas |
| V5 | Criação do histórico de tarefas |
| V6 | Criação dos comentários das tarefas |
| V7 | Preservação do histórico após exclusão das tarefas |
| V8 | Associação do histórico de tarefas aos projetos |
| V9 | Implementação de subtarefas |
| V10 | Criação das séries de recorrência e suas configurações |
| V11 | Inclusão do controle de geração da próxima ocorrência |
| V12 | Criação do histórico das séries de recorrência |
| V13 | Criação dos lembretes e notificações, além dos campos de fuso horário |
| V14 | Inclusão dos tipos de lembrete nas séries e alteração da unicidade dos lembretes |
| V15 | Criação das dependências entre tarefas |
| V16 | Tornar opcional a associação entre notificações e lembretes |

As migrations são executadas pelo Flyway, mantendo o histórico das alterações estruturais do banco.

---

## 9. Diferenças importantes entre JPA e SQL

O mapeamento JPA e as migrations devem ser analisados em conjunto, pois representam perspectivas diferentes da persistência.

Durante a análise do Fluxora, foram identificadas algumas particularidades:

### 9.1. TaskReminder e Task

A entidade `TaskReminder` possui um relacionamento obrigatório com `Task`, utilizando `@ManyToOne`.

Entretanto, a migration V13 não declara uma chave estrangeira para `task_reminders.task_id`.

Isso significa que o relacionamento existe no mapeamento JPA, mas sua integridade referencial não está garantida por uma FK no PostgreSQL.

### 9.2. Notification e Task

A entidade `Notification` armazena `taskId` como `Long`, sem utilizar um relacionamento JPA com `Task`.

A migration também não declara uma chave estrangeira para `notifications.task_id`.

Essa associação é mantida pelo identificador da tarefa.

### 9.3. Notification e TaskReminder

A entidade permite notificações sem lembrete.

Essa característica está refletida na migration V16, que remove a obrigatoriedade de `reminder_id`.

### 9.4. TaskHistory e Task

O relacionamento com a tarefa é opcional na entidade.

Isso corresponde à migration V7, que permite `task_id` nulo e utiliza `ON DELETE SET NULL`.

Essa configuração preserva os registros históricos mesmo após a exclusão da tarefa.

---

## 10. Considerações finais

O banco de dados do Fluxora foi desenvolvido para suportar uma aplicação de gerenciamento de projetos e tarefas com funcionalidades avançadas.

Sua estrutura contempla:

- Separação de dados por usuários e projetos;
- Participação de múltiplos usuários nos projetos;
- Organização de tarefas por categorias;
- Hierarquia entre tarefas e subtarefas;
- Controle de responsáveis e criadores;
- Histórico de alterações;
- Comentários;
- Recorrência de tarefas;
- Lembretes e notificações;
- Dependências entre tarefas.

A utilização do Flyway permite evoluir o esquema de forma controlada, enquanto o Hibernate valida a compatibilidade entre as entidades Java e as tabelas existentes.

As restrições do PostgreSQL complementam as validações da aplicação, protegendo a integridade dos dados e reduzindo a possibilidade de inconsistências.

O resultado é uma estrutura relacional organizada, versionada e preparada para sustentar as funcionalidades atuais do Fluxora.