# Vitalis

Sistema de gestão hospitalar com frontend React/Next.js (Pages Router), API Spring Boot e persistência MongoDB.

## Como executar com Docker

Com o Docker instalado, suba o sistema inteiro (MongoDB, backend e frontend) a partir da raiz:

```sh
docker compose up -d --build
```

Por padrão, abra [http://localhost:3000](http://localhost:3000); a API fica em `http://localhost:8080`. As portas padrão podem ser substituídas no `.env` pelas variáveis `VITALIS_FRONTEND_PORT`, `VITALIS_BACKEND_PORT` e `VITALIS_MONGODB_PORT`. Na primeira vez, o build das imagens baixa as dependências do Maven e do npm e leva alguns minutos.

- `docker compose logs -f backend` mostra o log do backend.
- `docker compose down` para tudo, mantendo os dados. `docker compose down -v` também apaga o banco local.
- Depois de mudar o código, rode `docker compose up -d --build` de novo.

Sem configuração, o backend usa o MongoDB do próprio compose. Para usar o MongoDB Atlas, copie o `.env.example` para `.env` e preencha `MONGODB_URI` com a URI terminada em `/vitalis`. O `.env` não é versionado.

## Como executar sem Docker

Com Node.js 20.9 ou superior, execute a partir da raiz do repositório:

```sh
cd frontend
npm ci
npm run dev
```

Abra [http://localhost:3000](http://localhost:3000). Para rodar em produção, execute `npm run build` e depois `npm start` dentro de `frontend`.

### Backend Spring Boot

Com Java 17+, Maven 3.6.3+ e Docker, execute a partir da raiz:

```sh
docker compose up -d
mvn -f backend/pom.xml test
mvn -f backend/pom.xml spring-boot:run
```

A API roda em `http://localhost:8080` e grava os dados no MongoDB, então cadastros e histórico continuam disponíveis depois de reiniciar o backend.

### Banco de dados

O `docker compose up -d` sobe um MongoDB 7 em replica set, necessário para as transações. Sem configuração, o backend usa `mongodb://localhost:27017/vitalis?directConnection=true` e os testes usam o banco `vitalis_test`, que é esvaziado a cada execução.

Para usar outro servidor, como o MongoDB Atlas, defina `MONGODB_URI` com uma URI que termine no nome do banco (por exemplo, `.../vitalis`). Nos testes, use `MONGODB_TEST_URI` com um banco terminado em `_test`. Não versione URIs com usuário e senha.

Ao iniciar, o backend aplica as migrações pendentes, que criam as coleções, a validação de esquema e os índices. O modelo persistente, as regras garantidas pelo banco e como criar uma nova migração estão em [docs/banco-de-dados.md](docs/banco-de-dados.md). O frontend encaminha as requisições por `/api/vitalis`. Se o backend rodar em outro endereço, configure `VITALIS_API_URL` no ambiente do Next.js.

Para verificar a integração, cadastre um paciente, um profissional e um quarto pelas telas do frontend. Depois, agende uma consulta e registre uma internação para o paciente. Confira os registros nas listagens, na ficha do paciente e no painel. A internação também atualiza a ocupação do quarto. Na tela de consultas, confirme, inicie e conclua o atendimento; na de emergências, registre, inicie e conclua um atendimento da fila. O painel mostra os indicadores do período escolhido.

### API de pacientes, quartos e internações

- `POST /pacientes` cadastra um paciente com `nome` e `cpf` (os demais campos são opcionais). `GET /pacientes?busca=` busca por nome ou CPF e `GET /pacientes/{id}` traz o cadastro.
- `PUT /pacientes/{id}/contato` atualiza `telefone`, `email` e `endereco`; `PATCH /pacientes/{id}/situacao` recebe `{"ativo": false}` para inativar.
- `GET /pacientes/{id}/internacoes` lista o histórico de internações do paciente, com entrada, alta e quarto.
- `POST /quartos` cadastra um quarto com `numero`, `andar`, `tipo` (`ENFERMARIA`, `ISOLAMENTO`, `UTI` ou `SUITE`) e `capacidade`. `GET /quartos`, `GET /quartos/{id}` e `GET /quartos/disponiveis` consultam a ocupação.
- `POST /internacoes` interna o paciente com `pacienteId`, `profissionalId` e `quartoId` (`dataPrevistaAlta` e `observacoes` são opcionais). `GET /internacoes` aceita `?ativas=`, `?pacienteId=` e `?quartoId=`.
- `PATCH /internacoes/{id}/alta` registra a alta e libera o leito; `PATCH /internacoes/{id}/previsao-alta` e `POST /internacoes/{id}/observacoes` atualizam a internação ativa.

### API de consultas e indicadores

- `POST /consultas` agenda uma consulta `ROTINA` (com clínico geral) ou `ESPECIALIZADA` (com especialista da mesma `especialidade`), com `pacienteId`, `profissionalId`, `data`, `horario` e `motivo`.
- `GET /consultas` aceita `?pacienteId=`, `?situacao=` (`AGENDADO`, `CONFIRMADO`, `EM_ANDAMENTO`, `CONCLUIDO`, `CANCELADO` ou `NAO_COMPARECEU`) e `?profissionalId=`, combinados livremente. `GET /consultas/{id}` busca uma consulta.
- `PATCH /consultas/{id}/confirmar`, `/realizar`, `/cancelar` e `/nao-compareceu` mudam a situação. `PATCH /consultas/{id}/reagendar` recebe `{"data": "2026-12-10", "horario": "09:00"}` e `PATCH /consultas/{id}/concluir` recebe `{"observacoes": "..."}`.
- `GET /indicadores?inicio=2026-12-01&fim=2026-12-31` devolve a quantidade de consultas realizadas (concluídas) no período, de atendimentos por modalidade, de quartos disponíveis e ocupados e de atendimentos por profissional.

### API de profissionais

- `POST /profissionais` cadastra `CLINICO_GERAL`, `ESPECIALISTA` ou `CIRURGIAO`.
- `GET /profissionais` lista todos os cadastrados.
- `GET /profissionais?area=Cardiologia` lista os profissionais disponíveis com área correspondente, ignorando maiúsculas, minúsculas e espaços nas pontas.
- `GET /profissionais/{id}` busca um cadastro.

Exemplo de corpo JSON para `POST /profissionais`:

```json
{
  "categoria": "ESPECIALISTA",
  "nome": "Helena Martins",
  "registro": "CRM 48291",
  "telefone": "(31) 3333-1234",
  "email": "helena@example.com",
  "especialidade": "Cardiologia"
}
```

`ESPECIALISTA` exige `especialidade`, `CIRURGIAO` exige `areaCirurgica` e `CLINICO_GERAL` usa a área `Clínica geral`. O campo `disponivel` é opcional e assume `true`.

### API de emergências, cirurgias e salas

- `POST /emergencias` registra um atendimento com `pacienteId`, `profissionalId` e `prioridade` (`BAIXA`, `MODERADA`, `ALTA` ou `CRITICA`).
- `GET /emergencias` lista a fila, da maior prioridade para a menor. Aceita `?prioridade=`, `?status=`, `?pacienteId=` e `?profissionalId=`.
- `GET /emergencias/{id}`, `PATCH /emergencias/{id}/iniciar`, `PATCH /emergencias/{id}/concluir` e `POST /emergencias/{id}/observacoes` acompanham o atendimento.
- `POST /salas` cadastra uma sala cirúrgica com `numero` e `andar`. `GET /salas`, `GET /salas/{id}` e `GET /salas/{id}/reservas?ativas=` consultam salas e reservas.
- `GET /salas/disponiveis?inicio=2026-12-10T08:00&fim=2026-12-10T10:00` lista as salas livres no intervalo.
- `POST /cirurgias` agenda o procedimento e reserva a sala na mesma operação.
- `GET /cirurgias` aceita `?status=` e `?pacienteId=`. `GET /cirurgias/{id}`, `PATCH /cirurgias/{id}/iniciar`, `/concluir` e `/cancelar` acompanham o procedimento. Cancelar libera a sala.
- `PUT /cirurgias/{id}/observacoes-pre-operatorias` e `PUT /cirurgias/{id}/observacoes-pos-operatorias` recebem `{"texto": "..."}`.

Exemplo de corpo JSON para `POST /cirurgias`:

```json
{
  "pacienteId": 1,
  "cirurgiaoId": 2,
  "salaId": 1,
  "descricao": "Apendicectomia",
  "tipo": "Eletiva",
  "dataHoraPrevista": "2026-12-10T08:00",
  "duracaoMinutos": 120,
  "observacoesPreOperatorias": "Jejum de 8 horas"
}
```

A cirurgia exige um cirurgião disponível, paciente ativo e data futura. A sala não pode ter outra reserva que se sobreponha ao horário, e o cirurgião e o paciente não podem ter outro atendimento nesse intervalo.

### Regras de agenda e exceções

Consultas e cirurgias compartilham uma agenda conferida no banco, na mesma transação que grava o atendimento:

- um profissional não pode ter dois atendimentos no mesmo horário;
- um paciente não pode ter dois atendimentos simultâneos, seja consulta ou cirurgia (a cirurgia ocupa o intervalo da reserva da sala, com o fim livre);
- uma sala cirúrgica não pode ter reservas sobrepostas;
- consulta de rotina exige clínico geral, consulta especializada exige especialista da mesma área e cirurgia exige cirurgião.

Cancelar uma consulta, registrar o não comparecimento ou cancelar uma cirurgia libera o horário. Se dois pedidos disputam o mesmo horário ao mesmo tempo, o banco grava só um.

As regras de negócio violadas lançam exceções personalizadas, que a API transforma em respostas `ProblemDetail`:

| Exceção | Quando | HTTP |
| --- | --- | --- |
| `AtendimentoIndisponivelException` | Profissional, paciente ou sala já ocupados no horário, ou profissional indisponível | 409 |
| `ProfissionalIncompativelException` | Profissional sem a modalidade, a especialidade ou a habilitação cirúrgica exigida | 409 |
| `QuartoSemVagasException` | Internação em quarto sem leito disponível | 409 |
| `ConflitoException` e `ConsultaConflitoException` | Outras operações inválidas para a situação atual, como concluir uma consulta cancelada | 409 |
| `DadosInvalidosException` | Campos obrigatórios ausentes ou inválidos | 400 |
| `RecursoNaoEncontradoException` | Id inexistente | 404 |

### Filtros, ordenação e indicadores com interfaces funcionais

As consultas de informação recebem o comportamento como interface funcional em vez de ter um método para cada critério:

- `ConsultaService.listar` combina `Predicate<Consulta>` com `and` para os filtros de paciente, situação e profissional;
- `QuartoService.listarDisponiveis` usa o `Predicate<Quarto>` `Quarto::isDisponivel`;
- `AtendimentoEmergencialService.ORDEM_PRIORIDADE` é um `Comparator` que ordena a fila por prioridade e, na mesma prioridade, por chegada;
- `IndicadoresService` usa um `Predicate` para as consultas realizadas no período e um método `agrupar` que recebe a chave como `Function`, usado na contagem por profissional.

### Testes

`mvn -f backend/pom.xml test` roda os testes JUnit. Os testes de entidade conferem as regras sem banco; os de serviço e de API usam o banco `vitalis_test` e cobrem sucesso e bloqueio para:

- compatibilidade entre profissional e modalidade, disponibilidade do profissional e atendimentos simultâneos (`ConsultaApiTest`, `CirurgiaApiTest`, `AgendaServiceTest`);
- vagas, capacidade, alta e internações simultâneas do mesmo paciente, inclusive em pedidos concorrentes (`InternacaoTest`, `QuartoTest`, `InternacaoServiceTest`, `InternacaoApiTest`);
- lançamento das exceções personalizadas, filtros e indicadores (`IndicadoresApiTest`, `AtendimentoEmergencialServiceTest`).

O modelo de classes atual, incluindo a herança de `Atendimento`, as consultas e o histórico médico, está em [docs/modelagem.md](docs/modelagem.md). O histórico do paciente reúne consultas concluídas, internações, emergências e cirurgias persistidas.

## Estrutura

```text
vitalis/
├── backend/                  # API Spring Boot
│   └── src/main/java/br/com/vitalis/
│       ├── controller/       # Rotas HTTP
│       ├── service/          # Fluxos e regras da aplicação
│       ├── entity/           # Entidades do domínio
│       ├── document/         # Documentos persistidos no MongoDB
│       ├── repository/       # Acesso ao MongoDB com Spring Data
│       ├── mapper/            # Conversão entre documentos e entidades
│       ├── model/            # Dados de entrada/saída, enums e validações
│       └── exceptions/       # Exceções e respostas de erro
├── docs/                     # Documentação acadêmica e técnica
└── frontend/
    ├── components/           # Uma pasta por componente, com .js e .module.css
    ├── lib/                  # Cliente da API e formatação
    ├── pages/                # Rotas do Pages Router
    ├── public/               # Arquivos estáticos
    └── styles/
        ├── globals.css       # Variáveis, estilos básicos e espaçamento das páginas
        └── PageContent.module.css
```
