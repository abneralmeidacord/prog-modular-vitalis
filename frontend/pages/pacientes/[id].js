import { useRouter } from 'next/router';
import Avatar from '../../components/Avatar/Avatar';
import Button from '../../components/Button/Button';
import CardHeader from '../../components/CardHeader/CardHeader';
import PageHeader from '../../components/PageHeader/PageHeader';
import PatientCard from '../../components/PatientCard/PatientCard';
import RequestStatus from '../../components/RequestStatus/RequestStatus';
import StatusBadge from '../../components/StatusBadge/StatusBadge';
import Timeline from '../../components/Timeline/Timeline';
import { useApi } from '../../lib/api';
import { formatarData, iniciais, statusConsulta, formatarDataHora } from '../../lib/format';
import styles from '../../styles/PageContent.module.css';

const statusAtendimento = {
  AGUARDANDO_AVALIACAO: 'Aguardando avaliação',
  AGENDADO: 'Agendado',
  EM_ANDAMENTO: 'Em andamento',
  CONCLUIDO: 'Concluído',
  CANCELADO: 'Cancelado',
};

const prioridadeEmergencia = {
  CRITICA: 'Crítica',
  ALTA: 'Alta',
  MODERADA: 'Moderada',
  BAIXA: 'Baixa',
};

export default function FichaPaciente() {
  const { query } = useRouter();
  const id = typeof query.id === 'string' ? encodeURIComponent(query.id) : '';
  const cadastro = useApi(id && '/pacientes/' + id);
  const consultas = useApi(id && '/consultas?pacienteId=' + id);
  const internacoes = useApi(id && '/pacientes/' + id + '/internacoes');
  const emergencias = useApi(id && '/emergencias?pacienteId=' + id);
  const cirurgias = useApi(id && '/cirurgias?pacienteId=' + id);
  const paciente = cadastro.data;
  const requisicoesHistorico = [consultas, internacoes, emergencias, cirurgias];
  const historico = {
    loading: requisicoesHistorico.some(request => request.loading),
    error: requisicoesHistorico.find(request => request.error)?.error || '',
    data: [
      ...(consultas.data || [])
        .filter(({ consulta }) => consulta.status === 'CONCLUIDA')
        .map(({ id, consulta }) => ({
          key: 'consulta-' + id,
          when: consulta.dataHoraInicio,
          title: 'Consulta · ' + consulta.profissional.area,
          date: formatarDataHora(consulta.dataHoraInicio),
          description: [statusConsulta[consulta.status]?.label, consulta.motivo, consulta.observacoes]
            .filter(Boolean).join(' · '),
        })),
      ...(internacoes.data || []).map(internacao => ({
        key: 'internacao-' + internacao.id,
        when: internacao.dataEntrada,
        title: 'Internação · Quarto ' + internacao.quarto.numero,
        date: 'Entrada em ' + formatarDataHora(internacao.dataEntrada),
        description: [
          internacao.dataEfetivaAlta
            ? 'Alta em ' + formatarDataHora(internacao.dataEfetivaAlta)
            : 'Em internação',
          ...internacao.observacoes,
        ].join(' · '),
      })),
      ...(emergencias.data || []).map(emergencia => ({
        key: 'emergencia-' + emergencia.id,
        when: emergencia.dataHoraInicio || '',
        title: 'Emergência · ' + (prioridadeEmergencia[emergencia.prioridade] || emergencia.prioridade),
        date: emergencia.dataHoraInicio
          ? 'Iniciada em ' + formatarDataHora(emergencia.dataHoraInicio)
          : 'Aguardando início',
        description: [
          statusAtendimento[emergencia.status] || emergencia.status,
          emergencia.profissional?.nome,
          ...(emergencia.observacoes || []),
        ].filter(Boolean).join(' · '),
      })),
      ...(cirurgias.data || []).map(cirurgia => ({
        key: 'cirurgia-' + cirurgia.id,
        when: cirurgia.dataHoraEfetiva || cirurgia.dataHoraPrevista,
        title: 'Cirurgia · ' + cirurgia.descricao,
        date: cirurgia.dataHoraEfetiva
          ? 'Iniciada em ' + formatarDataHora(cirurgia.dataHoraEfetiva)
            + ' · Prevista para ' + formatarDataHora(cirurgia.dataHoraPrevista)
          : 'Prevista para ' + formatarDataHora(cirurgia.dataHoraPrevista),
        description: [
          statusAtendimento[cirurgia.status] || cirurgia.status,
          cirurgia.tipo,
          cirurgia.profissional?.nome,
          cirurgia.reservaSala?.sala?.numero && 'Sala ' + cirurgia.reservaSala.sala.numero,
          cirurgia.observacoesPreOperatorias,
          cirurgia.observacoesPosOperatorias,
          ...(cirurgia.observacoes || []),
        ].filter(Boolean).join(' · '),
      })),
    ].sort((a, b) => (b.when || '').localeCompare(a.when || '')),
  };

  return (
    <section>
      <PageHeader eyebrow="Pacientes / Ficha clínica" title={paciente?.nome || 'Ficha do paciente'}
        description="Cadastro, vínculos e histórico de atendimentos."
        action={{ href: '/pacientes', label: '← Voltar para pacientes', variant: 'ghost' }} />
      <RequestStatus request={cadastro} />
      {paciente && (
        <div className={styles.detailGrid}>
          <PatientCard>
            <Avatar size="large">{iniciais(paciente.nome)}</Avatar>
            <h2>{paciente.nome}</h2>
            <p>CPF {paciente.cpf}</p>
            <hr />
            <dl>
              <dt>Data de nascimento</dt><dd>{formatarData(paciente.dataNascimento)}</dd>
              <dt>Telefone</dt><dd>{paciente.telefone || '—'}</dd>
              <dt>E-mail</dt><dd>{paciente.email || '—'}</dd>
              <dt>Endereço</dt><dd>{paciente.endereco || '—'}</dd>
              <dt>Situação</dt>
              <dd><StatusBadge tone={paciente.ativo ? 'ok' : 'danger'}>{paciente.ativo ? 'Ativo' : 'Inativo'}</StatusBadge></dd>
            </dl>
            {paciente.observacoes && <p>{paciente.observacoes}</p>}
            {paciente.ativo && <Button href={'/nova-consulta?pacienteId=' + id} variant="secondary">+ Nova consulta</Button>}
          </PatientCard>
          <article className="surface">
            <CardHeader title="Histórico de atendimentos"
              description="Consultas concluídas, internações, emergências e cirurgias do paciente" />
            <RequestStatus request={historico} empty="Nenhum atendimento registrado." />
            <Timeline events={historico.data.map(event => ({
              ...event,
              date: event.date ?? formatarData(event.when),
            }))} />
          </article>
        </div>
      )}
    </section>
  );
}
