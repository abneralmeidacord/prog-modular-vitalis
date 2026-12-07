# Banco de dados do Vitalis

O backend grava os dados no **MongoDB**, acessado pelo Spring Data MongoDB. Este documento descreve o modelo persistente e os contratos de acesso a dados.

## Como iniciar o banco localmente

O Vitalis usa transações para que uma operação rejeitada não deixe alterações pela metade. O MongoDB só aceita transações em **replica set**, por isso o `docker-compose.yml` da raiz já sobe o banco como replica set de um nó.

1. Com o Docker instalado, na raiz do repositório:

   ```sh
   docker compose up -d
   ```

2. Aguarde o contêiner `vitalis-mongodb` ficar `healthy` (`docker compose ps`). Na primeira subida, o replica set `rs0` é iniciado sozinho.
3. Rode o backend. Sem configurar nada, ele usa `mongodb://localhost:27017/vitalis?directConnection=true`.

Para usar outro servidor, como um cluster do MongoDB Atlas, defina a variável de ambiente `MONGODB_URI` antes de rodar o backend. A URI precisa terminar com o nome do banco:

```sh
# PowerShell
$env:MONGODB_URI = "mongodb+srv://usuario:senha@cluster.exemplo.mongodb.net/vitalis"
# bash
export MONGODB_URI="mongodb+srv://usuario:senha@cluster.exemplo.mongodb.net/vitalis"
```

Não versione URIs com usuário e senha. Comandos úteis: `docker compose down` para parar e `docker compose down -v` para apagar os dados.

### Testes

Os testes usam o banco `vitalis_test`, no mesmo servidor, e o esvaziam no início de cada execução. Suba o banco antes de rodar `mvn -f backend/pom.xml test`. Para usar outro servidor nos testes, defina `MONGODB_TEST_URI`; o nome do banco precisa terminar em `_test`.

## Esquema e migrações

O esquema é versionado no código:

- `backend/src/main/resources/db/esquema/v1/` e `v2/` têm um JSON Schema por coleção. O MongoDB rejeita documentos fora desse formato.
- `backend/src/main/java/br/com/vitalis/migration/` tem as migrações. Ao iniciar, o backend aplica as pendentes, em ordem, e registra cada uma na coleção `migracoes`.

| Versão | O que faz |
| --- | --- |
| V1 | Cria pacientes, profissionais, quartos, internações, consultas, emergências e cirurgias, com os índices iniciais |
| V2 | Cria salas cirúrgicas e reservas de sala, e os índices de listagem de emergências e cirurgias |

Para mudar o esquema, crie uma nova classe `V3...` que implemente `Migracao`, com `versao()` igual a 3, e uma pasta `db/esquema/v3/` se os esquemas mudarem. Uma migração já aplicada nunca é editada.

## Coleções

Os IDs continuam numéricos e sequenciais, como na API em memória. A coleção `contadores` guarda o último ID de cada coleção. Os vínculos entre documentos são feitos pelo ID numérico.

| Coleção | Entidade | Vínculos | Regras garantidas pelo banco |
| --- | --- | --- | --- |
| `pacientes` | `Paciente` | — | CPF único (`cpf_unico`) |
| `profissionais` | `Profissional` (`categoria` define a subclasse) | — | Registro único, sem diferenciar maiúsculas (`registro_unico`) |
| `quartos` | `Quarto` | — | Número único (`numero_unico`); `ocupados` entre 0 e `capacidade`, que vai de 1 a 8 |
| `internacoes` | `Internacao` | `pacienteId`, `profissionalId`, `quartoId` | No máximo uma internação ativa por paciente (`uma_internacao_ativa_por_paciente`) |
| `consultas` | `ConsultaRotina` / `ConsultaEspecializada` (`tipo`) | `pacienteId`, `profissionalId` | Um horário por profissional entre as consultas que ocupam a agenda (`um_horario_por_profissional`) |
| `emergencias` | `AtendimentoEmergencial` | `pacienteId`, `profissionalId` | — |
| `cirurgias` | `ProcedimentoCirurgico` | `pacienteId`, `cirurgiaoId` | — |
| `salas` | `Sala` | — | Número único (`numero_unico`) |
| `reservas_salas` | `ReservaSala` | `salaId`, `cirurgiaId`, `cirurgiaoId` | Uma reserva por cirurgia (`uma_reserva_por_cirurgia`) |
| `contadores` | — | — | Um documento por coleção, com o último ID gerado |
| `migracoes` | — | — | Uma entrada por migração aplicada |

O histórico médico não tem coleção própria. Ao carregar um paciente, o backend remonta o `HistoricoMedico` com as consultas, internações, emergências e cirurgias que apontam para o seu ID. O domínio mantém consultas separadas de `Atendimento`, pois possuem ciclo de vida e identificador persistido próprios; o histórico inclui somente consultas concluídas em `getConsultasRealizadas()`.

## Contratos de acesso a dados

As camadas seguem a organização do backend:

```text
controller → service → repository (Spring Data) → MongoDB
                  ↘ mapper (documento ↔ entidade)
```

- `document/` tem o formato gravado de cada coleção. Cada documento tem `de(entidade)` para gravar e, quando a entidade não depende de outras, `paraEntidade()` para ler.
- `repository/` tem as interfaces do Spring Data e o `SequenciaRepository`, que gera os IDs.
- `mapper/MapeadorDominio` remonta as entidades com os vínculos: o paciente volta com o histórico, e a internação aponta para o mesmo paciente, profissional e quarto. As consultas do histórico são recompostas pelos seus IDs de paciente e profissional. Dentro de uma mesma leitura, cada registro é carregado uma vez.
- As entidades ganharam métodos `restaurar(...)`, que recriam o estado gravado (status, ocupação, alta, observações) sem repetir as regras de criação. Eles são usados só pela persistência.

Os services continuam com as mesmas assinaturas, então os controllers e os contratos REST não mudaram.

## Transações e consistência

Os services são `@Transactional`. Em internar, a ocupação do quarto e a internação são gravadas juntas; na alta, a liberação do leito e a data de alta também. Se uma regra de domínio rejeitar a operação, nada é gravado.

Quando duas requisições disputam o mesmo registro ao mesmo tempo, o banco barra a segunda: pelo índice único (CPF, registro, número do quarto, internação ativa, horário do profissional) ou por conflito entre transações. A API responde 409.

Na cirurgia, o procedimento e a reserva da sala também são gravados juntos, e cancelar a cirurgia cancela a reserva. Antes de reservar, o backend confere se a sala está livre no intervalo. Para que duas reservas simultâneas na mesma sala não passem juntas, cada reserva altera o documento da sala dentro da transação, e o MongoDB rejeita uma das duas.

Consultas e cirurgias passam pela mesma agenda (`AgendaService`), conferida no banco: o profissional não pode ter dois atendimentos no mesmo horário e o paciente não pode ter dois atendimentos simultâneos. A consulta ocupa o seu horário; a cirurgia, o intervalo da reserva da sala. A agenda consulta `consultas` (as que ocupam a agenda) e `reservas_salas` (as ativas). Pelo mesmo motivo da sala, cada agendamento altera o documento do paciente e o do profissional (campo `agendamentosRegistrados`) dentro da transação; assim, dois agendamentos simultâneos para a mesma pessoa não passam juntos.

Os IDs são reservados fora da transação. Uma operação rejeitada pode deixar um intervalo na numeração, mas nunca um registro parcial.

## Rotas de emergência, cirurgia e salas

**Emergência (`/emergencias`).** Paciente, profissional e prioridade são obrigatórios. O paciente precisa estar ativo e o profissional, disponível. A listagem é a fila: maior prioridade primeiro e, na mesma prioridade, quem chegou antes. Uma emergência concluída não aceita novas observações.

**Salas (`/salas`) e reservas.** Toda cirurgia ocupa uma sala, do horário previsto até o fim da duração informada (de 1 a 1.440 minutos). Duas reservas conflitam quando os intervalos se sobrepõem; uma que começa exatamente quando a outra termina não conflita.

**Cirurgia (`/cirurgias`).** Exige um cirurgião disponível, paciente ativo, uma sala e uma data futura. O cirurgião e o paciente não podem ter outro atendimento (consulta ou cirurgia) no intervalo. Só pode ser cancelada enquanto está agendada; depois de iniciada, segue para a conclusão. A reserva de uma cirurgia concluída continua registrada como histórico de uso da sala.
