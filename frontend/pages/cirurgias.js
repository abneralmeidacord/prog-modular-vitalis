import { useState } from 'react';
import DataTable from '../components/DataTable/DataTable';
import PageHeader from '../components/PageHeader/PageHeader';
import StatusBadge from '../components/StatusBadge/StatusBadge';
import { apiRequest, useApi } from '../lib/api';
import { formatarDataHora } from '../lib/format';

const tones = { AGENDADO: 'wait', EM_ANDAMENTO: 'info', CONCLUIDO: 'ok', CANCELADO: 'danger' };

export default function Cirurgias() {
  const [refresh, setRefresh] = useState(0);
  const [erro, setErro] = useState('');
  const request = useApi('/cirurgias?refresh=' + refresh);
  const cirurgias = request.data || [];

  async function mudarSituacao(id, acao) {
    setErro('');
    try {
      await apiRequest(`/cirurgias/${id}/${acao}`, { method: 'PATCH' });
      setRefresh(value => value + 1);
    } catch (error) {
      setErro(error.message);
    }
  }

  return (
    <section>
      <PageHeader eyebrow="Atendimentos" title="Cirurgias"
        description="Acompanhe a agenda e a situação dos procedimentos cirúrgicos."
        action={{ href: '/nova-cirurgia', label: '＋ Agendar cirurgia' }} />
      {erro && <p role="alert" className="surface">{erro}</p>}
      <DataTable request={{ ...request, data: cirurgias }} empty="Nenhuma cirurgia cadastrada." colSpan={6}>
        <thead><tr><th>Procedimento</th><th>Paciente</th><th>Cirurgião</th><th>Sala</th><th>Início previsto</th><th>Situação</th></tr></thead>
        <tbody>{cirurgias.map(cirurgia => (
          <tr key={cirurgia.id}>
            <td><b>{cirurgia.descricao}</b><br />{cirurgia.tipo}</td>
            <td>{cirurgia.paciente.nome}</td>
            <td>{cirurgia.profissional.nome}</td>
            <td>{cirurgia.reservaSala?.sala.numero || '—'}</td>
            <td>{formatarDataHora(cirurgia.dataHoraPrevista)}</td>
            <td>
              <StatusBadge tone={tones[cirurgia.status] || 'info'}>{cirurgia.status}</StatusBadge>
              {cirurgia.status === 'AGENDADO' && <button type="button" onClick={() => mudarSituacao(cirurgia.id, 'iniciar')}>Iniciar</button>}
              {cirurgia.status === 'EM_ANDAMENTO' && <button type="button" onClick={() => mudarSituacao(cirurgia.id, 'concluir')}>Concluir</button>}
              {cirurgia.status === 'AGENDADO' && <button type="button" onClick={() => mudarSituacao(cirurgia.id, 'cancelar')}>Cancelar</button>}
            </td>
          </tr>
        ))}</tbody>
      </DataTable>
    </section>
  );
}
