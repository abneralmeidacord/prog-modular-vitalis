import styles from './DashboardStats.module.css';

export default function DashboardStats({ indicadores }) {
  const modalidades = indicadores.atendimentosPorModalidade || {};
  const profissionais = indicadores.atendimentosPorProfissional || [];
  const totalPorProfissional = profissionais.reduce((soma, item) => soma + item.total, 0);
  return (
    <section className={styles.stats}>
      <article><span>Consultas realizadas no período</span><strong>{indicadores.consultasRealizadasNoPeriodo}</strong></article>
      <article>
        <span>Atendimentos por modalidade</span>
        <strong>{Object.values(modalidades).reduce((soma, total) => soma + total, 0)}</strong>
        <small>{Object.entries(modalidades).map(([tipo, total]) => `${tipo.toLowerCase()}: ${total}`).join(' · ')}</small>
      </article>
      <article><span>Quartos disponíveis / ocupados</span><strong>{indicadores.quartosDisponiveis} / {indicadores.quartosOcupados}</strong></article>
      <article><span>Atendimentos por profissional</span>
        <strong>{totalPorProfissional}</strong>
        <small>{profissionais.length
          ? profissionais.map(item => `${item.profissional}: ${item.total}`).join(' · ')
          : 'Sem atendimentos registrados'}</small>
      </article>
    </section>
  );
}
