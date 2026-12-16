# Fluxora — Documentação do Backend

## 1. Introdução

O Fluxora é uma aplicação voltada ao gerenciamento de projetos e tarefas, oferecendo recursos para organizar atividades, acompanhar seu progresso e facilitar a colaboração entre usuários.

O backend é responsável por implementar as regras de negócio, gerenciar a persistência dos dados, controlar o acesso dos usuários e disponibilizar os recursos da aplicação por meio de uma API REST.

Esta documentação apresenta a arquitetura, as tecnologias, as funcionalidades e as decisões técnicas utilizadas no desenvolvimento do backend.

## 2. Objetivo do sistema

O objetivo do Fluxora é fornecer uma estrutura organizada para o gerenciamento de projetos e tarefas, permitindo que usuários criem projetos, organizem atividades, acompanhem sua execução e controlem as relações entre tarefas.

A aplicação busca oferecer recursos que facilitem tanto o planejamento quanto o acompanhamento do trabalho.

## 3. Funcionalidades principais

O backend contempla as seguintes funcionalidades:

### 3.1. Gerenciamento de usuários
- Cadastro de usuários.
- Autenticação.
- Controle de acesso.

### 3.2. Gerenciamento de projetos
- Criação e gerenciamento de projetos.
- Associação de usuários aos projetos.
- Gerenciamento de membros e papéis.

### 3.3. Gerenciamento de tarefas
- Criação, consulta, atualização e exclusão de tarefas.
- Controle de status e prioridades.
- Atribuição de responsáveis.
- Organização de tarefas em projetos.

### 3.4. Subtarefas e checklists
- Organização hierárquica de tarefas.
- Criação e gerenciamento de subtarefas.
- Organização de itens de checklist.

### 3.5. Tarefas recorrentes
- Configuração de recorrência.
- Geração de novas ocorrências.
- Sincronização de lembretes com tarefas recorrentes.

### 3.6. Lembretes de vencimento
- Gerenciamento de lembretes associados às tarefas.
- Controle de vencimentos.
- Notificações relacionadas aos lembretes.

### 3.7. Dependências entre tarefas
- Associação de dependências entre tarefas.
- Prevenção de dependências circulares.
- Identificação de tarefas bloqueadas.
- Controle de transições de status conforme as dependências.
- Notificações quando tarefas são desbloqueadas.

## 4. Arquitetura do backend

O backend utiliza uma arquitetura organizada em camadas, separando responsabilidades entre componentes.

Os principais pacotes são:

| Pacote | Responsabilidade |
|---|---|
| `config` | Configurações da aplicação |
| `controller` | Exposição dos endpoints REST |
| `dto` | Transferência de dados entre cliente e servidor |
| `entity` | Representação das entidades persistidas |
| `enums` | Definição de valores enumerados |
| `exception` | Tratamento de exceções |
| `mapper` | Conversão entre objetos |
| `repository` | Acesso e operações no banco de dados |
| `service` | Implementação das regras de negócio |
| `validation` | Validações de dados |

## 5. Organização da documentação

A documentação está dividida em arquivos Markdown dentro do diretório `docs/`.

Cada documento aborda uma parte específica do backend, permitindo consultar a arquitetura, as funcionalidades e os detalhes técnicos de maneira independente.

## 6. Escopo

Esta documentação contempla o backend do Fluxora, incluindo:

- Arquitetura e organização do código.
- Tecnologias utilizadas.
- Persistência e modelagem de dados.
- Autenticação e autorização.
- Regras de negócio.
- Endpoints da API REST.
- Estratégia de testes.
- Configuração e execução da aplicação.