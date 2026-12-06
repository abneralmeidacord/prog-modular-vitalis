import { useState } from 'react';
import Link from 'next/link';
import { apiRequest, useApi } from '../lib/api';
import PageHeader from '../components/PageHeader/PageHeader';
import DataTable from '../components/DataTable/DataTable';
import StatusBadge from '../components/StatusBadge/StatusBadge';
import RequestStatus from '../components/RequestStatus/RequestStatus';

const prioridades = ['CRITICA', 'ALTA', 'MODERADA', 'BAIXA'];

export default function Emergencias() {
  const [filtroPrioridade, setFiltroPrioridade] = useState('');
  const [filtroStatus, setFiltroStatus] = useState('');
  const [filtroPaciente, setFiltroPaciente] = useState('');
  const [filtroProfissional, setFiltroProfissional] = useState('');
  const [atualizacao, setAtualizacao] = useState(0);
  const pacientes = useApi('/pacientes');
  const profissionais = useApi('/profissionais');
  const query = new URLSearchParams();
  if (filtroPrioridade) query.set('prioridade', filtroPrioridade);
  if (filtroStatus) query.set('status', filtroStatus);
  if (filtroPaciente) query.set('pacienteId', filtroPaciente);
  if (filtroProfissional) query.set('profissionalId', filtroProfissional);
  const request = useApi('/emergencias' + '?' + (query.size ? query.toString() + '&' : '') + '_=' + atualizacao);
  const [error, setError] = useState('');
  const [pending, setPending] = useState(0);

  async function alterarStatus(id, acao) {
    setError('');
    setPending(id);
    try {
      await apiRequest('/emergencias/' + id + '/' + acao, { method: 'PATCH' });
      setAtualizacao(value => value + 1);
    } catch (err) {
      setError(err.message);
    } finally {
      setPending(0);
    }
  }

  return (
    <section>
      <PageHeader eyebrow="Atendimentos" title="Emergências"
        description="Acompanhe a fila de atendimento, organizada da maior para a menor prioridade."
        action={{ href: '/nova-emergencia', label: '＋ Registrar emergência' }} />
      <div className="surface" style={{ padding: 16, display: 'flex', gap: 12, flexWrap: 'wrap' }}>
        <label>Prioridade
          <select value={filtroPrioridade} onChange={e => setFiltroPrioridade(e.target.value)}>
            <option value="">Todas</option>
            {prioridades.map(p => <option key={p}>{p}</option>)}
          </select>
        </label>
        <label>Status
          <select value={filtroStatus} onChange={e => setFiltroStatus(e.target.value)}>
            <option value="">Todos</option>
            <option value="AGUARDANDO_AVALIACAO">Aguardando avaliação</option>
            <option value="EM_ANDAMENTO">Em andamento</option>
            <option value="CONCLUIDO">Concluído</option>
          </select>
        </label>
        <label>Paciente
          <select value={filtroPaciente} onChange={e => setFiltroPaciente(e.target.value)}>
            <option value="">Todos</option>
            {(pacientes.data || []).map(item => <option key={item.id} value={item.id}>{item.nome}</option>)}
          </select>
        </label>
        <label>Profissional responsável
          <select value={filtroProfissional} onChange={e => setFiltroProfissional(e.target.value)}>
            <option value="">Todos</option>
            {(profissionais.data || []).map(item => <option key={item.id} value={item.id}>{item.nome}</option>)}
          </select>
        </label>
      </div>
      {error && <p role="alert">{error}</p>}
      <DataTable request={request} empty="Nenhuma emergência encontrada." colSpan={6}>
        <thead><tr><th>Paciente</th><th>Profissional</th><th>Prioridade</th><th>Status</th><th>Início</th><th>Ações</th></tr></thead>
        <tbody>
          {request.data?.map(item => (
            <tr key={item.id}>
              <td>{item.paciente.nome}</td>
              <td>{item.profissional.nome}</td>
              <td><b>{item.prioridade}</b></td>
              <td><StatusBadge tone={item.status === 'CONCLUIDO' ? 'ok' : item.status === 'EM_ANDAMENTO' ? 'info' : 'warning'}>{item.status}</StatusBadge></td>
              <td>{item.dataHoraInicio ? new Date(item.dataHoraInicio).toLocaleString('pt-BR') : '—'}</td>
              <td>
                {item.status === 'AGUARDANDO_AVALIACAO' && <button disabled={pending === item.id} onClick={() => alterarStatus(item.id, 'iniciar')}>Iniciar</button>}
                {item.status === 'EM_ANDAMENTO' && <button disabled={pending === item.id} onClick={() => alterarStatus(item.id, 'concluir')}>Concluir</button>}
              </td>
            </tr>
          ))}
        </tbody>
      </DataTable>
    </section>
  );
}
