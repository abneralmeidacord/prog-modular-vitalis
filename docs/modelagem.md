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
  +boolean ativo
  +HistoricoMedico historicoMedico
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
}
class Internacao {
  +Quarto quarto
  +LocalDateTime dataEntrada
  +LocalDate dataPrevistaAlta
  +LocalDateTime dataEfetivaAlta
  +registrarAlta(LocalDateTime)
}
class AtendimentoEmergencial {
  +PrioridadeEmergencia prioridade
  +StatusAtendimento status
  +iniciar(LocalDateTime)
  +concluir()
}
class ProcedimentoCirurgico {
  +String descricao
  +String tipo
  +LocalDateTime dataHoraPrevista
  +LocalDateTime dataHoraEfetiva
  +StatusAtendimento status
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
}
class Sala {
  +Long id
  +String numero
  +String andar
}
class ReservaSala {
  +long cirurgiaId
  +long cirurgiaoId
  +LocalDateTime inicio
  +LocalDateTime fim
  +Status status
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
```

Os documentos MongoDB guardam IDs de vínculo. O `MapeadorDominio` resolve esses IDs para objetos do domínio durante a leitura e recompõe o histórico do paciente, sem criar uma coleção separada para `HistoricoMedico`.
