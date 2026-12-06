import Link from 'next/link';
import { useRouter } from 'next/router';
import { useRef, useState } from 'react';
import { apiRequest, useApi } from '../lib/api';
import { formatarData, formatarDataHora, iniciais } from '../lib/format';
import Avatar from '../components/Avatar/Avatar';
import Button from '../components/Button/Button';
import DataTable from '../components/DataTable/DataTable';
import PageHeader from '../components/PageHeader/PageHeader';
import StatusBadge from '../components/StatusBadge/StatusBadge';
import styles from '../styles/PageContent.module.css';

export default function Internacoes() {
  const { query } = useRouter();
  const filtro = typeof query.quartoId === 'string' ? '?ativas=true&quartoId=' + encodeURIComponent(query.quartoId) : '';
  const internacoes = useApi('/internacoes' + filtro);
  const [altas, setAltas] = useState({});
  const [altaPendente, setAltaPendente] = useState(null);
  const [mensagem, setMensagem] = useState(null);
  const enviando = useRef(false);
  const registros = internacoes.data
    ?.map(internacao => altas[internacao.id] ?? internacao)
    .filter(internacao => !filtro || internacao.ativa);

  async function registrarAlta(event, internacao) {
    event.preventDefault();
    if (enviando.current || !window.confirm('Registrar alta para ' + internacao.paciente.nome + '?')) return;

    enviando.current = true;
    setAltaPendente(internacao.id);
    setMensagem(null);
    try {
      const atualizada = await apiRequest('/internacoes/' + internacao.id + '/alta', {
        method: 'PATCH',
        data: {},
      });
      setAltas(anteriores => ({ ...anteriores, [atualizada.id]: atualizada }));
      setMensagem({ texto: 'Alta registrada em ' + formatarDataHora(atualizada.dataEfetivaAlta) + '.' });
    } catch (error) {
      setMensagem({ erro: true, texto: error.message });
    } finally {
      enviando.current = false;
      setAltaPendente(null);
    }
  }

  return (
    <section>
      <PageHeader
        eyebrow="Atendimentos"
        title="Internações"
        description="Admissão, quarto, profissional responsável e previsão de alta."
        action={{ href: "/nova-internacao", label: "＋ Nova internação" }}
      />
      {mensagem && <p role={mensagem.erro ? 'alert' : 'status'}>{mensagem.texto}</p>}
      <DataTable request={{ ...internacoes, data: registros }} empty="Nenhuma internação encontrada." colSpan={7}>
        <thead>
          <tr>
            <th>Paciente</th>
            <th>Profissional</th>
            <th>Quarto</th>
            <th>Previsão de alta</th>
            <th>Alta registrada</th>
            <th>Status</th>
            <th>Ações</th>
          </tr>
        </thead>
        <tbody>
          {registros?.map(internacao => (
            <tr key={internacao.id}>
              <td><Link className={styles.person} href={'/pacientes/' + internacao.paciente.id}>
                <Avatar size="small">{iniciais(internacao.paciente.nome)}</Avatar><b>{internacao.paciente.nome}</b>
              </Link></td>
              <td>{internacao.profissional.nome}</td>
              <td>{internacao.quarto.numero}{internacao.quarto.andar ? ' · ' + internacao.quarto.andar : ''}</td>
              <td>{formatarData(internacao.dataPrevistaAlta)}</td>
              <td>{internacao.dataEfetivaAlta ? formatarDataHora(internacao.dataEfetivaAlta) : '—'}</td>
              <td><StatusBadge tone={internacao.ativa ? 'info' : 'ok'}>{internacao.ativa ? 'Ativa' : 'Encerrada'}</StatusBadge></td>
              <td>{internacao.ativa && (
                <form onSubmit={event => registrarAlta(event, internacao)}>
                  <Button type="submit" variant="secondary" disabled={altaPendente !== null}>
                    {altaPendente === internacao.id ? 'Registrando…' : 'Registrar alta'}
                  </Button>
                </form>
              )}</td>
            </tr>
          ))}
        </tbody>
      </DataTable>
    </section>
  );
}
