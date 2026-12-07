import { useState } from 'react';
import { apiRequest, useApi } from '../lib/api';
import { formatarData, statusConsulta } from '../lib/format';
import DataTable from '../components/DataTable/DataTable';
import PageHeader from '../components/PageHeader/PageHeader';
import StatusBadge from '../components/StatusBadge/StatusBadge';

export default function Consultas() {
  const pacientes = useApi('/pacientes');
  const profissionais = useApi('/profissionais');
  const [busca, setBusca] = useState('');
  const [data, setData] = useState('');
  const [status, setStatus] = useState('');
  const [pacienteId, setPacienteId] = useState('');
  const [profissionalId, setProfissionalId] = useState('');
  const [atualizacao, setAtualizacao] = useState(0);
  const [erro, setErro] = useState('');
  const [pendente, setPendente] = useState(0);
  const [conclusao, setConclusao] = useState({ id: 0, observacoes: '' });
  const statusApi = { AGENDADA: 'AGENDADO', CONFIRMADA: 'CONFIRMADO', EM_ATENDIMENTO: 'EM_ANDAMENTO', CONCLUIDA: 'CONCLUIDO', CANCELADA: 'CANCELADO', NAO_COMPARECEU: 'NAO_COMPARECEU' };
  const filtros = new URLSearchParams();
  if (pacienteId) filtros.set('pacienteId', pacienteId);
  if (status) filtros.set('situacao', statusApi[status] || status);
  if (profissionalId) filtros.set('profissionalId', profissionalId);
  filtros.set('_', String(atualizacao));
  const consultas = useApi('/consultas?' + filtros.toString());
  const nomes = new Map((pacientes.data || []).map(paciente => [paciente.id, paciente.nome]));
  const termo = busca.trim().toLowerCase();
  const filtradas = (consultas.data || []).filter(({ consulta }) =>
    (!data || consulta.data === data) && (!status || consulta.status === status) &&
    [nomes.get(consulta.pacienteId), consulta.profissional.nome]
      .some(nome => nome?.toLowerCase().includes(termo)));

  async function executar(id, acao, data) {
    setErro('');
    setPendente(id);
    try {
      await apiRequest('/consultas/' + id + '/' + acao, { method: 'PATCH', data });
      setConclusao({ id: 0, observacoes: '' });
      setAtualizacao(valor => valor + 1);
    } catch (error) {
      setErro(error.message);
    } finally {
      setPendente(0);
    }
  }

  function concluir(event, id) {
    event.preventDefault();
    executar(id, 'concluir', { observacoes: conclusao.observacoes });
  }

  return (
    <section>
      <PageHeader
        eyebrow="Atendimentos"
        title="Agenda de consultas"
        description="Pacientes e profissionais vinculados em cada horário."
        action={{ href: "/nova-consulta", label: "＋ Agendar consulta" }}
      />
      {erro && <p role="alert" className="surface">{erro}</p>}
      <DataTable request={{ ...consultas, data: filtradas }} empty="Nenhuma consulta encontrada." colSpan={6}
        toolbar={
          <>
            <input aria-label="Buscar por paciente ou profissional" placeholder="Buscar por paciente ou profissional"
              value={busca} onChange={event => setBusca(event.target.value)} />
            <input aria-label="Filtrar por data" type="date" value={data} onChange={event => setData(event.target.value)} />
            <select aria-label="Filtrar por status" value={status} onChange={event => setStatus(event.target.value)}>
              <option value="">Todos os status</option>
              {Object.entries(statusConsulta).map(([valor, item]) => <option key={valor} value={valor}>{item.label}</option>)}
            </select>
            <select aria-label="Filtrar por paciente" value={pacienteId} onChange={event => setPacienteId(event.target.value)}>
              <option value="">Todos os pacientes</option>
              {(pacientes.data || []).map(paciente => <option key={paciente.id} value={paciente.id}>{paciente.nome}</option>)}
            </select>
            <select aria-label="Filtrar por profissional responsável" value={profissionalId} onChange={event => setProfissionalId(event.target.value)}>
              <option value="">Todos os profissionais</option>
              {(profissionais.data || []).map(profissional => <option key={profissional.id} value={profissional.id}>{profissional.nome}</option>)}
            </select>
          </>
        }
      >
        <thead>
          <tr>
            <th>Horário</th>
            <th>Paciente</th>
            <th>Profissional</th>
            <th>Especialidade</th>
            <th>Status</th>
            <th>Ações</th>
          </tr>
        </thead>
        <tbody>
          {filtradas.map(({ id, consulta }) => (
            <tr key={id}>
              <td><b>{formatarData(consulta.data)} · {consulta.horario.slice(0, 5)}</b></td>
              <td>{nomes.get(consulta.pacienteId) || 'Paciente #' + consulta.pacienteId}</td>
              <td>{consulta.profissional.nome}</td>
              <td>{consulta.especialidade || consulta.profissional.area}</td>
              <td><StatusBadge tone={statusConsulta[consulta.status]?.tone || 'info'}>
                {statusConsulta[consulta.status]?.label || consulta.status}
              </StatusBadge></td>
              <td>
                {consulta.status === 'AGENDADA' &&
                  <button type="button" disabled={pendente === id} onClick={() => executar(id, 'confirmar')}>Confirmar</button>}
                {['AGENDADA', 'CONFIRMADA'].includes(consulta.status) && <>
                  <button type="button" disabled={pendente === id} onClick={() => executar(id, 'realizar')}>Iniciar atendimento</button>
                  <button type="button" disabled={pendente === id} onClick={() => executar(id, 'nao-compareceu')}>Não compareceu</button>
                  <button type="button" disabled={pendente === id} onClick={() => executar(id, 'cancelar')}>Cancelar</button>
                </>}
                {consulta.status === 'EM_ATENDIMENTO' && (conclusao.id === id
                  ? <form onSubmit={event => concluir(event, id)}>
                      <input aria-label="Observações da consulta" placeholder="Observações da consulta" required
                        value={conclusao.observacoes}
                        onChange={event => setConclusao({ id, observacoes: event.target.value })} />
                      <button type="submit" disabled={pendente === id}>Salvar conclusão</button>
                      <button type="button" onClick={() => setConclusao({ id: 0, observacoes: '' })}>Voltar</button>
                    </form>
                  : <button type="button" onClick={() => setConclusao({ id, observacoes: '' })}>Concluir</button>)}
              </td>
            </tr>
          ))}
        </tbody>
      </DataTable>
    </section>
  );
}
