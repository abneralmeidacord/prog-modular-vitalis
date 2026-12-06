import CadastroSelect from '../components/CadastroSelect/CadastroSelect';
import RequestStatus from '../components/RequestStatus/RequestStatus';
import { useApi } from '../lib/api';
import FormCard from '../components/FormCard/FormCard';
import PageHeader from '../components/PageHeader/PageHeader';
import RulesCard from '../components/RulesCard/RulesCard';

export default function NovaEmergencia() {
  const pacientes = useApi('/pacientes');
  const profissionais = useApi('/profissionais');
  const disponiveis = (pacientes.data || []).filter(p => p.ativo);
  const profissionaisDisponiveis = (profissionais.data || []).filter(p => p.disponivel);

  function toPayload(fields) {
    return {
      pacienteId: Number(fields.pacienteId),
      profissionalId: Number(fields.profissionalId),
      prioridade: fields.prioridade,
    };
  }

  return (
    <section>
      <PageHeader eyebrow="Atendimentos / Emergências" title="Registrar emergência"
        description="Vincule o paciente e o profissional responsável e defina a prioridade."
        action={{ href: '/emergencias', label: '← Voltar para emergências', variant: 'ghost' }} />
      <RequestStatus request={{ ...pacientes, data: disponiveis }} empty="Cadastre um paciente ativo antes de registrar uma emergência." />
      <RequestStatus request={{ ...profissionais, data: profissionaisDisponiveis }} empty="Cadastre um profissional disponível antes de registrar uma emergência." />
      <FormCard endpoint="/emergencias" destination="/emergencias" toPayload={toPayload}
        disabled={!disponiveis.length || !profissionaisDisponiveis.length}
        description="O registro entra na fila de acordo com a prioridade selecionada."
        submitLabel="Registrar emergência">
        <CadastroSelect label="Paciente" name="pacienteId" options={disponiveis} />
        <CadastroSelect label="Profissional responsável" name="profissionalId" options={profissionaisDisponiveis} />
        <label>Prioridade
          <select name="prioridade" required defaultValue="">
            <option value="" disabled>Selecione</option>
            <option value="CRITICA">Crítica</option>
            <option value="ALTA">Alta</option>
            <option value="MODERADA">Moderada</option>
            <option value="BAIXA">Baixa</option>
          </select>
        </label>
      </FormCard>
      <RulesCard title="Regras desta tela" items={[
        'Paciente e profissional são obrigatórios.',
        'O paciente deve estar ativo e o profissional disponível.',
        'A emergência deve ser iniciada antes de ser concluída.',
      ]} />
    </section>
  );
}
