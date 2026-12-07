const resources = new Set(['pacientes', 'profissionais', 'quartos', 'salas', 'consultas', 'internacoes', 'cirurgias',
  'emergencias', 'indicadores']);

// Ações que mudam a situação de um registro existente: /{recurso}/{id}/{ação}.
const acoesPatch = {
  internacoes: ['alta'],
  cirurgias: ['iniciar', 'concluir', 'cancelar'],
  emergencias: ['iniciar', 'concluir'],
  consultas: ['confirmar', 'reagendar', 'realizar', 'concluir', 'cancelar', 'nao-compareceu'],
};
const acoesPut = {
  cirurgias: ['observacoes-pre-operatorias', 'observacoes-pos-operatorias'],
};

function acaoPermitida(acoes, resource, segments) {
  return segments.length === 2 && /^\d+$/.test(segments[0]) && Boolean(acoes[resource]?.includes(segments[1]));
}

export default async function vitalisApi(req, res) {
  const [resource, ...segments] = req.query.path;

  if (!resources.has(resource) || segments.some(segment => !/^[a-z0-9-]+$/.test(segment))) {
    return res.status(404).json({ detail: 'Recurso não encontrado.' });
  }

  const { method } = req;
  const allowedMethods = acaoPermitida(acoesPatch, resource, segments) ? ['GET', 'POST', 'PATCH']
    : acaoPermitida(acoesPut, resource, segments) ? ['GET', 'POST', 'PUT'] : ['GET', 'POST'];
  if (!allowedMethods.includes(method)) {
    res.setHeader('Allow', allowedMethods.join(', '));
    return res.status(405).json({ detail: 'Método não permitido.' });
  }

  const backend = (process.env.VITALIS_API_URL || 'http://127.0.0.1:8080').replace(/\/+$/, '');
  const query = new URL(req.url, 'http://localhost').search;
  const endpoint = backend + '/' + [resource, ...segments].join('/') + query;

  try {
    const upstream = await fetch(endpoint, {
      method,
      ...(method === 'POST' || ((method === 'PATCH' || method === 'PUT') && req.body != null) ? {
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(req.body),
      } : {}),
      signal: AbortSignal.timeout(15000),
    });
    const body = await upstream.text();
    const contentType = upstream.headers.get('content-type');
    const location = upstream.headers.get('location');

    if (contentType) res.setHeader('Content-Type', contentType);
    if (location?.startsWith('/' + resource + '/')) res.setHeader('Location', '/api/vitalis' + location);
    return res.status(upstream.status).send(body);
  } catch {
    return res.status(502).json({ detail: 'Não foi possível conectar ao backend do Vitalis.' });
  }
}
