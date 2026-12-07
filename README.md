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

Para verificar a integração, cadastre um paciente, um profissional e um quarto pelas telas do frontend. Depois, agende uma consulta e registre uma internação para o paciente. Confira os registros nas listagens, na ficha do paciente e no painel. A internação também atualiza a ocupação do quarto.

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

A cirurgia exige um cirurgião disponível, paciente ativo e data futura. A sala e o cirurgião não podem ter outra reserva que se sobreponha ao horário.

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
