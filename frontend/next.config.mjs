import path from 'node:path';
import { fileURLToPath } from 'node:url';

const raizFrontend = path.dirname(fileURLToPath(import.meta.url));

export default {
  turbopack: {
    root: raizFrontend,
  },
  async redirects() {
    return ['/ficha-mariana', '/ficha-rafael'].map(source => ({
      source, destination: '/pacientes', permanent: false,
    }));
  },
};
