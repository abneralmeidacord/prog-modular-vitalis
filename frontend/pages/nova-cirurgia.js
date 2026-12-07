import CadastroSelect from '../components/CadastroSelect/CadastroSelect';
import FormCard from '../components/FormCard/FormCard';
import PageHeader from '../components/PageHeader/PageHeader';
import RequestStatus from '../components/RequestStatus/RequestStatus';
import RulesCard from '../components/RulesCard/RulesCard';
import { useApi } from '../lib/api';

export default function NovaCirurgia() {
  const pacientes = useApi('/pacientes');
  const profissionais = useApi('/profissionais');
  const salas = useApi('/salas');
  const pacientesAtivos = (pacientes.data || []).filter(paciente => paciente.ativo);
  const cirurgioes = (profissionais.data || []).filter(profissional =>
    profissional.disponivel && profissional.categoria === 'CIRURGIAO');

  function toPayload(fields) {
    return {
      ...fields,
      pacienteId: Number(fields.pacienteId),
      cirurgiaoId: Number(fields.cirurgiaoId),
      salaId: Number(fields.salaId),
      duracaoMinutos: Number(fields.duracaoMinutos),
      dataHoraPrevista: fields.dataHoraPrevista + ':00',
    };
  }

  return (
    <section>
      <PageHeader eyebrow="Atendimentos / Cirurgias" title="Agendar cirurgia"
        description="Vincule o paciente, o cirurgião e a sala para reservar o procedimento."
        action={{ href: '/cirurgias', label: '← Voltar para cirurgias', variant: 'ghost' }} />
      <RequestStatus request={{ ...pacientes, data: pacientesAtivos }} empty="Cadastre um paciente ativo para agendar." />
      <RequestStatus request={{ ...profissionais, data: cirurgioes }} empty="Cadastre um cirurgião disponível." />
      <RequestStatus request={salas} empty="Cadastre uma sala cirúrgica para agendar." />
      <FormCard endpoint="/cirurgias" destination="/cirurgias" toPayload={toPayload}
        disabled={!pacientesAtivos.length || !cirurgioes.length || !salas.data?.length}
        description="Conflitos de agenda e sala são exibidos pela API."
        submitLabel="Confirmar cirurgia">
        <CadastroSelect label="Paciente" name="pacienteId" options={pacientesAtivos} />
        <CadastroSelect label="Cirurgião" name="cirurgiaoId" options={cirurgioes}
          describe={item => item.nome + ' · ' + item.area} />
        <CadastroSelect label="Sala" name="salaId" options={salas.data || []}
          describe={item => item.numero + (item.andar ? ' · ' + item.andar : '')} />
        <label>Descrição<input name="descricao" required /></label>
        <label>Tipo de cirurgia<input name="tipo" required /></label>
        <label>Data e hora prevista<input name="dataHoraPrevista" type="datetime-local" required /></label>
        <label>Duração prevista em minutos<input name="duracaoMinutos" type="number" min="1" max="1440" required /></label>
        <label data-wide="true">Observações pré-operatórias<textarea name="observacoesPreOperatorias" /></label>
      </FormCard>
      <RulesCard title="Regras desta tela" items={[
        'A cirurgia exige paciente ativo, cirurgião disponível e sala cadastrada.',
        'A duração deve ser de 1 a 1440 minutos e a data prevista precisa estar no futuro.',
        'A sala e o cirurgião não podem ter outra reserva sobreposta.',
        'O paciente e o cirurgião não podem ter outro atendimento no mesmo período.',
      ]} />
    </section>
  );
}
