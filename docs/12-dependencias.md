# 12. Dependências entre tarefas

## 1. Visão geral

O Fluxora permite estabelecer dependências entre tarefas de um mesmo projeto.

Uma dependência representa uma relação em que uma tarefa precisa aguardar a conclusão de outra antes de poder avançar para determinados estados.

Exemplo:

- Tarefa A: Desenvolver o backend.
- Tarefa B: Desenvolver o frontend.
- Tarefa C: Realizar a integração.

Nesse cenário:

- B depende de A.
- C depende de B.

Enquanto A não estiver concluída, B não poderá iniciar.
Enquanto B não estiver concluída, C não poderá iniciar.

O módulo permite:

- Criar dependências entre tarefas.
- Remover dependências existentes.
- Consultar as dependências de uma tarefa.
- Consultar as tarefas que dependem de uma determinada tarefa.
- Consultar o estado de bloqueio.
- Impedir dependências duplicadas.
- Impedir dependências circulares.
- Bloquear o início e a conclusão de tarefas com dependências pendentes.
- Notificar responsáveis quando suas tarefas forem desbloqueadas.

## 2. Arquitetura

As principais classes envolvidas são:

| Classe | Responsabilidade |
|---|---|
| `TaskDependency` | Entidade que representa uma dependência. |
| `TaskDependencyService` | Regras de negócio das dependências. |
| `TaskDependencyController` | Endpoints REST do módulo. |
| `TaskDependencyRepository` | Consultas e persistência das dependências. |
| `TaskDependencyResponse` | Representação de uma tarefa relacionada. |
| `TaskDependencyStatusResponse` | Representação do estado de bloqueio. |
| `TaskService` | Integração das dependências com o ciclo de vida das tarefas. |
| `NotificationService` | Criação de notificações de tarefas desbloqueadas. |

O fluxo principal segue:

`Controller → Service → Repository → PostgreSQL`

O `TaskService` também participa do processo, garantindo que as regras de dependência sejam respeitadas durante a criação, atualização, conclusão e exclusão de tarefas.

## 3. Entidade TaskDependency

A entidade `TaskDependency` representa o relacionamento entre duas tarefas.

Tabela: `task_dependencies`.

Seus principais atributos são:

| Campo | Descrição |
|---|---|
| `id` | Identificador da dependência. |
| `task` | Tarefa que possui uma dependência. |
| `dependsOnTask` | Tarefa da qual a primeira depende. |
| `createdAt` | Data e hora de criação do relacionamento. |

Os dois relacionamentos são implementados com `@ManyToOne`, utilizando carregamento `LAZY`.

O construtor exige que ambas as tarefas sejam informadas e impede que uma tarefa dependa diretamente dela mesma.

O campo `createdAt` é preenchido durante a criação da entidade.

### 3.1. Direção da dependência

A direção do relacionamento é importante:

`task → dependsOnTask`

Isso significa que a tarefa armazenada em `task` depende da tarefa armazenada em `dependsOnTask`.

Exemplo:

Se a tarefa 10 depende da tarefa 5, o registro representa:

| task_id | depends_on_task_id |
|---|---|
| 10 | 5 |

Nesse caso, a tarefa 10 só poderá avançar quando a tarefa 5 estiver concluída.

## 4. Estados das tarefas e bloqueios

Os estados possíveis estão definidos em `TaskStatus`:

| Estado | Descrição |
|---|---|
| `TODO` | Tarefa pendente. |
| `IN_PROGRESS` | Tarefa em andamento. |
| `DONE` | Tarefa concluída. |
| `CANCELED` | Tarefa cancelada. |

Uma dependência é considerada pendente quando a tarefa da qual se depende possui qualquer estado diferente de `DONE`.

A consulta utilizada pelo repositório verifica:

`dependsOnTask.status <> DONE`

Portanto:

| Estado da tarefa dependente | É considerada pendência? |
|---|---|
| `TODO` | Sim |
| `IN_PROGRESS` | Sim |
| `DONE` | Não |
| `CANCELED` | Sim |

**Atenção:** uma tarefa cancelada não libera automaticamente as tarefas que dependem dela. Para a implementação atual, somente o estado `DONE` satisfaz uma dependência.

## 5. Criação de dependências

A criação é realizada pelo método:

`TaskDependencyService.addDependency()`

O serviço recebe:

- E-mail do usuário autenticado.
- Identificador do projeto.
- Identificador da tarefa principal.
- Identificador da tarefa da qual ela depende.

Antes de persistir a dependência, são realizadas diversas validações.

### 5.1. Validação de acesso

O sistema verifica se:

1. O usuário autenticado existe.
2. A tarefa principal existe e pertence a um projeto do qual o usuário é membro.
3. A tarefa da dependência também existe e está acessível ao usuário.
4. A tarefa principal pertence ao projeto informado.

Tarefas que não podem ser acessadas são tratadas como recursos não encontrados.

### 5.2. Mesmo projeto

As duas tarefas precisam pertencer ao mesmo projeto.

Caso contrário, a operação é rejeitada com HTTP 409.

Essa regra impede que uma tarefa de um projeto dependa de uma tarefa de outro projeto.

### 5.3. Dependências duplicadas

O sistema verifica se o relacionamento já existe por meio de:

`existsByTaskIdAndDependsOnTaskId()`

Se já existir uma dependência com a mesma direção, a criação é rejeitada.

O banco de dados também possui uma restrição de unicidade para o par de identificadores.

### 5.4. Dependência de si mesma

Uma tarefa não pode depender dela própria.

Essa validação existe tanto no serviço quanto no construtor da entidade.

A migração do banco também possui uma restrição para impedir esse relacionamento.

### 5.5. Tarefa já concluída

Uma tarefa em estado `DONE` somente pode receber dependências de outras tarefas que também estejam em `DONE`.

Se a tarefa principal já estiver concluída e a nova dependência ainda estiver pendente, a operação é rejeitada.

Isso evita introduzir uma dependência não satisfeita em uma tarefa que já foi concluída.

## 6. Prevenção de ciclos

Um dos principais cuidados do módulo é impedir dependências circulares.

Exemplo de ciclo inválido:

- A depende de B.
- B depende de C.
- C depende de A.

Nesse cenário, nenhuma tarefa poderia satisfazer corretamente a cadeia de dependências.

O sistema utiliza o método:

`hasTransitiveDependency()`

Esse método executa uma consulta SQL nativa com uma CTE recursiva (`WITH RECURSIVE`).

A consulta percorre a cadeia de dependências para verificar se a inclusão de um novo relacionamento criaria um ciclo.

Antes de adicionar a dependência, o serviço verifica se a tarefa da qual se deseja depender já possui, direta ou indiretamente, uma dependência que alcança a tarefa principal.

Se houver esse caminho, a operação é rejeitada com HTTP 409.

### 6.1. Exemplo válido

Considere:

- A depende de B.
- B depende de C.

Essa estrutura é válida, pois não existe um caminho de dependências que retorne à tarefa inicial.

### 6.2. Exemplo inválido

Considere:

- A depende de B.
- B depende de C.
- C tenta depender de A.

A terceira operação criaria um ciclo e seria rejeitada.

A prevenção ocorre na camada de serviço, complementada pelo controle transacional e bloqueio do projeto.

## 7. Bloqueio de tarefas

O bloqueio é determinado pela existência de dependências pendentes.

O método utilizado pelo repositório é:

`hasPendingDependencies(taskId)`

Ele verifica se existe pelo menos uma dependência cuja tarefa relacionada ainda não esteja em `DONE`.

Uma tarefa é considerada bloqueada quando essa consulta retorna verdadeiro.

### 7.1. Impedimento de início

Uma tarefa com dependências pendentes não pode passar para `IN_PROGRESS`.

O `TaskService` executa essa validação durante as operações de atualização de status.

Se houver dependências pendentes, a operação é rejeitada com HTTP 409.

### 7.2. Impedimento de conclusão

Uma tarefa com dependências pendentes também não pode passar para `DONE`.

A validação é executada tanto na atualização de status quanto no fluxo específico de conclusão.

Assim, não é possível concluir uma tarefa enquanto suas dependências ainda não estiverem satisfeitas.

### 7.3. Criação com dependências

Durante a criação de uma tarefa, o `TaskService` também verifica as dependências informadas.

Se alguma dependência ainda não estiver concluída, a tarefa não poderá ser criada diretamente nos estados:

- `IN_PROGRESS`
- `DONE`

Ela deverá ser criada em um estado que não viole essa regra, normalmente `TODO`.

## 8. Remoção de dependências

A remoção é realizada por:

`TaskDependencyService.removeDependency()`

O serviço:

1. Identifica o usuário autenticado.
2. Valida o acesso às duas tarefas.
3. Verifica se ambas pertencem ao mesmo projeto.
4. Bloqueia o projeto para a operação.
5. Localiza a dependência existente.
6. Verifica se a tarefa estava bloqueada.
7. Remove a dependência.
8. Executa o flush da operação.
9. Verifica novamente se existem dependências pendentes.

Se a tarefa deixar de estar bloqueada, estiver em `TODO` e possuir um responsável, uma notificação de desbloqueio será criada.

Se ainda existir outra dependência pendente, nenhuma notificação será enviada.

Isso evita avisar o responsável antes que todas as dependências sejam satisfeitas.

## 9. Consulta de dependências

O sistema permite consultar dois lados do relacionamento.

### 9.1. Dependências de uma tarefa

Método:

`findDependencies()`

Retorna as tarefas das quais a tarefa informada depende.

Exemplo:

Se a tarefa A depende de B e C, a consulta de dependências de A retorna B e C.

A resposta é paginada e utiliza `TaskDependencyResponse`.

### 9.2. Tarefas dependentes

Método:

`findDependents()`

Retorna as tarefas que dependem da tarefa informada.

Exemplo:

Se B e C dependem de A, a consulta de tarefas dependentes de A retorna B e C.

Essa consulta permite identificar quais tarefas podem ser afetadas pela conclusão ou exclusão de uma tarefa.

## 10. Consulta do estado de dependência

O método:

`getDependencyStatus()`

Retorna um resumo do estado de dependência da tarefa.

O DTO utilizado é `TaskDependencyStatusResponse`.

Seus campos são:

| Campo | Descrição |
|---|---|
| `taskId` | Identificador da tarefa consultada. |
| `blocked` | Indica se existem dependências pendentes. |
| `totalDependencies` | Quantidade total de dependências. |
| `pendingDependencies` | Quantidade de dependências ainda não concluídas. |

A regra utilizada é:

`blocked = pendingDependencies > 0`

Exemplo de resposta:

```json
{
  "taskId": 10,
  "blocked": true,
  "totalDependencies": 3,
  "pendingDependencies": 2
}
```

Nesse exemplo, a tarefa possui três dependências, sendo duas ainda pendentes.

## 11. Endpoints REST

O controller responsável é `TaskDependencyController`.

Prefixo:

`/api/projects/{projectId}/tasks/{taskId}/dependencies`

Todos os endpoints exigem autenticação.

| Método | Endpoint | Descrição | Resposta |
|---|---|---|---|
| POST | `/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}` | Adiciona uma dependência. | 201 |
| DELETE | `/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}` | Remove uma dependência. | 204 |
| GET | `/api/projects/{projectId}/tasks/{taskId}/dependencies` | Lista as dependências da tarefa. | 200 |
| GET | `/api/projects/{projectId}/tasks/{taskId}/dependencies/dependents` | Lista as tarefas que dependem dela. | 200 |
| GET | `/api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status` | Consulta o estado de bloqueio. | 200 |

As consultas de listagem recebem `Pageable`, permitindo paginação.

### 11.1. Adicionar dependência

Exemplo:

`POST /api/projects/1/tasks/10/dependencies/5`

Significado:

A tarefa 10 passa a depender da tarefa 5.

Não é necessário enviar um corpo JSON.

### 11.2. Remover dependência

Exemplo:

`DELETE /api/projects/1/tasks/10/dependencies/5`

Remove o relacionamento em que a tarefa 10 depende da tarefa 5.

### 11.3. Consultar dependências

Exemplo:

`GET /api/projects/1/tasks/10/dependencies`

Retorna as tarefas das quais a tarefa 10 depende.

### 11.4. Consultar tarefas dependentes

Exemplo:

`GET /api/projects/1/tasks/5/dependencies/dependents`

Retorna as tarefas que dependem da tarefa 5.

### 11.5. Consultar bloqueio

Exemplo:

`GET /api/projects/1/tasks/10/dependencies/dependency-status`

Retorna o resumo das dependências da tarefa 10.

## 12. Dependências na criação de tarefas

O módulo também está integrado ao processo de criação de tarefas.

O `TaskController` recebe o campo `dependencyTaskIds` por meio de `TaskRequest` e encaminha a lista ao `TaskService`.

Durante a criação, o serviço:

1. Verifica se a lista contém identificadores duplicados.
2. Localiza cada tarefa informada.
3. Verifica se todas pertencem ao mesmo projeto da nova tarefa.
4. Atualiza o contexto das entidades com `EntityManager.refresh()`.
5. Verifica se existem dependências pendentes.
6. Impede a criação em `IN_PROGRESS` ou `DONE` quando houver pendências.
7. Persiste a nova tarefa.
8. Cria os relacionamentos em `task_dependencies`.

A criação da tarefa e de suas dependências ocorre dentro da mesma transação.

Uma diferença importante é que, nesse fluxo, a tarefa principal ainda não existe no banco durante a validação inicial. Por isso, não há possibilidade de criar uma dependência para si própria por meio da lista de identificadores de dependência.

## 13. Notificações de tarefas desbloqueadas

O módulo de dependências está integrado ao `NotificationService`.

Quando uma tarefa deixa de possuir dependências pendentes, o responsável pode receber uma notificação.

A notificação utiliza:

- Título: `Task unlocked`
- Mensagem: `Your task is unlocked and ready to be started`

A notificação é criada sem vínculo obrigatório com um `TaskReminder`.

### 13.1. Quando uma dependência é concluída

Quando uma tarefa passa para `DONE`, o `TaskService` executa `notifyUnblockedTasks()`.

Esse método:

1. Busca as tarefas que dependem da tarefa concluída.
2. Recupera cada tarefa dependente.
3. Verifica se ela está em `TODO`.
4. Verifica se possui responsável.
5. Consulta se ainda existem dependências pendentes.
6. Cria uma notificação quando todas as dependências estiverem concluídas.

### 13.2. Quando uma dependência é removida

Durante a remoção de uma dependência, o `TaskDependencyService` verifica se a tarefa deixou de estar bloqueada.

Se ela estiver em `TODO` e possuir responsável, o serviço cria uma notificação.

### 13.3. Quando uma tarefa é excluída

O `TaskService` também considera as tarefas dependentes durante a exclusão.

Antes de excluir a tarefa principal e suas subtarefas, identifica quais tarefas dependem delas.

Após a exclusão, verifica quais tarefas:

- Continuam em `TODO`.
- Possuem responsável.
- Não possuem mais dependências pendentes.

Essas tarefas recebem notificações de desbloqueio.

## 14. Concorrência e transações

As operações de criação e remoção de dependências utilizam transações.

Além disso, o serviço utiliza o método:

`projectRepository.findByIdForUpdate()`

Esse método recupera o projeto com bloqueio pessimista de escrita.

Depois do bloqueio, as entidades das tarefas são atualizadas com:

`entityManager.refresh()`

O objetivo é reduzir problemas de concorrência quando operações diferentes tentam modificar dependências dentro do mesmo projeto.

O `TaskService` também utiliza o bloqueio do projeto ao validar dependências durante transições de estado.

Esse controle é especialmente importante porque a validação de dependências depende do estado atual de outras tarefas.

## 15. Persistência e restrições do banco

A tabela `task_dependencies` armazena os relacionamentos entre tarefas.

As principais restrições são:

- Chave primária em `id`.
- Chave estrangeira `task_id` para `tasks`.
- Chave estrangeira `depends_on_task_id` para `tasks`.
- Ambas as chaves estrangeiras possuem exclusão em cascata.
- Restrição de unicidade para o par `task_id` e `depends_on_task_id`.
- Restrição para impedir que `task_id` seja igual a `depends_on_task_id`.

As chaves estrangeiras com exclusão em cascata permitem que os relacionamentos sejam removidos quando uma das tarefas relacionadas é excluída.

A prevenção de ciclos indiretos não é implementada por uma restrição simples no banco. Ela é realizada pela consulta recursiva utilizada pelo serviço.

## 16. Repositório TaskDependencyRepository

O repositório estende `JpaRepository<TaskDependency, Long>`.

Principais métodos:

| Método | Finalidade |
|---|---|
| `findAllByTaskId()` | Lista dependências de uma tarefa. |
| `findAllByDependsOnTaskId()` | Lista tarefas que dependem de outra. |
| `existsByTaskIdAndDependsOnTaskId()` | Verifica se uma dependência já existe. |
| `hasPendingDependencies()` | Verifica se existem dependências não concluídas. |
| `hasTransitiveDependency()` | Verifica se existe um caminho de dependências que pode gerar ciclo. |
| `findDependentTaskIdsByDependsOnTaskIds()` | Identifica tarefas dependentes de um conjunto de tarefas. |
| `countAllDependencies()` | Conta todas as dependências de uma tarefa. |
| `countPendingDependencies()` | Conta as dependências ainda não concluídas. |

As consultas de contagem e bloqueio utilizam o estado da tarefa relacionada.

## 17. Regras de negócio consolidadas

| Regra | Comportamento |
|---|---|
| Dependência entre projetos diferentes | Não permitida. |
| Dependência de si própria | Não permitida. |
| Dependência duplicada | Não permitida. |
| Ciclos indiretos | Não permitidos. |
| Dependência adicionada a tarefa concluída | Somente se a dependência também estiver concluída. |
| Iniciar tarefa com dependência pendente | Não permitido. |
| Concluir tarefa com dependência pendente | Não permitido. |
| Remover dependência | Permitido se as tarefas forem acessíveis e pertencerem ao mesmo projeto. |
| Notificação de desbloqueio | Enviada quando a tarefa fica sem pendências, está em `TODO` e possui responsável. |
| Dependência cancelada | Continua sendo considerada pendente. |

## 18. Observações técnicas

Alguns pontos merecem atenção na evolução do módulo:

1. **Dependências canceladas:** atualmente, uma tarefa em `CANCELED` continua sendo considerada pendente. É importante decidir se esse comportamento é o desejado ou se o cancelamento deveria liberar as tarefas dependentes.

2. **Adição de dependência em tarefa em andamento:** o serviço permite adicionar uma dependência a uma tarefa em `IN_PROGRESS`, mesmo que a nova dependência ainda não esteja concluída. A validação impede novas transições para `IN_PROGRESS` ou `DONE`, mas não reverte automaticamente o estado atual. Vale definir se essa operação deve ser proibida.

3. **Notificações repetidas:** o sistema cria notificações quando identifica o desbloqueio, mas não foi identificada uma regra explícita de deduplicação dessas notificações. Vale avaliar esse comportamento em futuras evoluções.

4. **Concorrência:** o bloqueio pessimista do projeto ajuda a coordenar alterações simultâneas nas dependências. Os testes de integração devem continuar cobrindo cenários de concorrência e transições de estado.

5. **Ciclos:** a consulta recursiva protege contra ciclos indiretos. É importante preservar essa validação em qualquer novo fluxo que permita criar dependências.

---

**Documento:** `docs/12-dependencias.md`  
**Módulo:** Dependências entre tarefas  
**Projeto:** Fluxora