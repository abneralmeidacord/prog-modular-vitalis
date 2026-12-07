import { useState } from 'react';
import RequestStatus from '../components/RequestStatus/RequestStatus';
import { useApi } from '../lib/api';
import DashboardStats from '../components/DashboardStats/DashboardStats';
import PageHeader from '../components/PageHeader/PageHeader';
import QuickActions from '../components/QuickActions/QuickActions';

export default function Dashboard() {
  const hoje = new Intl.DateTimeFormat('sv-SE').format(new Date());
  const [inicio, setInicio] = useState(hoje.slice(0, 8) + '01');
  const [fim, setFim] = useState(hoje);
  const request = useApi(inicio && fim ? `/indicadores?inicio=${inicio}&fim=${fim}` : null);

  return (
    <section>
      <PageHeader
        eyebrow="Visão geral"
        title="Bom dia, Administração"
        description="Acompanhe a operação do hospital em um só lugar."
        action={{ href: "/nova-consulta", label: "＋ Novo atendimento" }}
        hero
      />
      <div className="surface" style={{ padding: 16, display: 'flex', gap: 12, alignItems: 'end', flexWrap: 'wrap', marginBottom: 18 }}>
        <label>Período inicial<input aria-label="Período inicial" type="date" value={inicio} onChange={event => setInicio(event.target.value)} /></label>
        <label>Período final<input aria-label="Período final" type="date" value={fim} onChange={event => setFim(event.target.value)} /></label>
      </div>
      <RequestStatus request={request} />
      {request.data && <DashboardStats indicadores={request.data} />}
      <QuickActions />
    </section>
  );
}
