# Modelo de domínio

Este diagrama representa as classes do backend e seus vínculos. `Atendimento` reúne paciente, profissional e observações para internações, emergências e cirurgias. `Consulta` é uma hierarquia separada: persiste o identificador do paciente e tem estados próprios de agenda. O histórico médico recompõe os dois tipos de registro ao carregar o paciente.

```mermaid
classDiagram
direction LR

class Paciente {
  +long id
  +String nome
  +String cpf
  +LocalDate dataNascimento
  +String observacoes
  +String telefone
  +String email
  +String endereco
  +boolean ativo
  +HistoricoMedico historicoMedico
  +calcularIdade() Integer
  +atualizarContato(String, String)
  +atualizarEndereco(String)
  +definirAtivo(boolean)
}

class HistoricoMedico {
  -List~Atendimento~ atendimentos
  -List~Consulta~ consultas
  +adicionarAtendimento(Atendimento)
  +adicionarConsulta(Consulta)
  +getConsultasRealizadas() List~Consulta~
  +getInternacoesRealizadas() List~Internacao~
  +getInformacoesRelevantes() List~String~
}

class Profissional {
  <<abstract>>
  +long id
  +String nome
  +String registro
  +String telefone
  +String email
  +boolean disponivel
  +Categoria categoria
  +String area
}
class ClinicoGeral
class Especialista {
  +String especialidade
}
class Cirurgiao {
  +String areaCirurgica
}

class Atendimento {
  <<abstract>>
  +long id
  +Paciente paciente
  +Profissional profissional
  +List~String~ observacoes
  +registrarObservacao(String)
  +LocalDateTime getDataHoraInicio()
}
class Internacao {
  +Quarto quarto
  +LocalDateTime dataEntrada
  +LocalDate dataPrevistaAlta
  +LocalDateTime dataEfetivaAlta
  +Status status
  +preverAlta(LocalDate)
  +registrarAlta(LocalDateTime)
}
class AtendimentoEmergencial {
  +PrioridadeEmergencia prioridade
  +StatusAtendimento status
  +LocalDateTime dataHoraInicio
  +iniciar(LocalDateTime)
  +concluir()
}
class ProcedimentoCirurgico {
  +String descricao
  +String tipo
  +LocalDateTime dataHoraPrevista
  +LocalDateTime dataHoraEfetiva
  +String observacoesPreOperatorias
  +String observacoesPosOperatorias
  +StatusAtendimento status
  +registrarObservacoesPreOperatorias(String)
  +registrarObservacoesPosOperatorias(String)
  +iniciar(LocalDateTime)
  +concluir()
  +cancelar()
}

class Consulta {
  <<abstract>>
  +long pacienteId
  +Profissional profissional
  +LocalDate data
  +LocalTime horario
  +String motivo
  +StatusAtendimento status
  +String observacoes
  +confirmar()
  +reagendar(LocalDate, LocalTime)
  +realizar()
  +concluir(String)
  +cancelar()
}
class ConsultaRotina
class ConsultaEspecializada {
  +String especialidade
}

class Quarto {
  +Long id
  +String numero
  +String andar
  +TipoQuarto tipo
  +int capacidade
  +int ocupados
  +int getDisponiveis()
  +boolean isDisponivel()
  +ocupar()
  +liberar()
}
class Sala {
  +Long id
  +String numero
  +String andar
}
class ReservaSala {
  +long id
  +Sala sala
  +long cirurgiaId
  +long cirurgiaoId
  +LocalDateTime inicio
  +LocalDateTime fim
  +Status status
  +conflitaCom(LocalDateTime, LocalDateTime) boolean
  +cancelar()
}
class PrioridadeEmergencia {
  <<enumeration>>
  BAIXA
  MODERADA
  ALTA
  CRITICA
}
class StatusAtendimento {
  <<enumeration>>
  AGUARDANDO_AVALIACAO
  AGENDADO
  CONFIRMADO
  EM_ANDAMENTO
  CONCLUIDO
  CANCELADO
  NAO_COMPARECEU
}
class TipoQuarto {
  <<enumeration>>
  ENFERMARIA
  ISOLAMENTO
  UTI
  SUITE
}
class "Profissional.Categoria" as CategoriaProfissional {
  <<enumeration>>
  CLINICO_GERAL
  ESPECIALISTA
  CIRURGIAO
}
class "Internacao.Status" as StatusInternacao {
  <<enumeration>>
  ATIVA
  ENCERRADA
}
class "ReservaSala.Status" as StatusReserva {
  <<enumeration>>
  ATIVA
  CANCELADA
}

Profissional <|-- ClinicoGeral
Profissional <|-- Especialista
Profissional <|-- Cirurgiao
Atendimento <|-- Internacao
Atendimento <|-- AtendimentoEmergencial
Atendimento <|-- ProcedimentoCirurgico
Consulta <|-- ConsultaRotina
Consulta <|-- ConsultaEspecializada

Paciente "1" *-- "1" HistoricoMedico : possui
HistoricoMedico "1" o-- "0..*" Atendimento : histórico
HistoricoMedico "1" o-- "0..*" Consulta : histórico
Atendimento "0..*" --> "1" Paciente : paciente
Atendimento "0..*" --> "1" Profissional : responsável
Consulta "0..*" --> "1" Profissional : responsável
Consulta ..> Paciente : pacienteId
Internacao "0..*" --> "1" Quarto : ocupa
ProcedimentoCirurgico "1" o-- "0..1" ReservaSala : reserva
ReservaSala "0..*" --> "1" Sala : agenda
ProcedimentoCirurgico "0..*" --> "1" Cirurgiao : responsável
Profissional --> CategoriaProfissional : categoria
AtendimentoEmergencial --> PrioridadeEmergencia : prioridade
AtendimentoEmergencial --> StatusAtendimento : status
ProcedimentoCirurgico --> StatusAtendimento : status
Consulta --> StatusAtendimento : status
Internacao --> StatusInternacao : status
ReservaSala --> StatusReserva : status
Quarto --> TipoQuarto : tipo
```

Os documentos MongoDB guardam IDs de vínculo. O `MapeadorDominio` resolve esses IDs para objetos do domínio durante a leitura e recompõe o histórico do paciente, sem criar uma coleção separada para `HistoricoMedico`.
