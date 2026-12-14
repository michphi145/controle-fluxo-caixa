import http from 'k6/http';
import { Rate, Trend } from 'k6/metrics';

const URL = `${__ENV.SALDO_URL || 'http://127.0.0.1:8082'}/api/v1/movimentos-diarios/${__ENV.DATA}`;
const CRED = __ENV.CONSULTA_CRED_B64;
const ESPERADO = Number(__ENV.LIQUIDO_ESPERADO);

const corretasNoPrazo = new Rate('consultas_corretas_no_prazo');
const latenciaSucesso = new Trend('latencia_sucesso', true);

export const options = {
  scenarios: {
    pico: {
      executor: 'constant-arrival-rate',
      rate: 50,
      timeUnit: '1s',
      duration: '300s',
      preAllocatedVUs: 100,
      maxVUs: 200,
    },
  },
  thresholds: {
    consultas_corretas_no_prazo: ['rate>=0.95'],
    latencia_sucesso: ['p(95)<300'],
  },
};

export default function () {
  const res = http.get(URL, {
    headers: { Authorization: `Basic ${CRED}` },
    timeout: '2s',
  });

  let valorCorreto = false;
  if (res.status === 200) {
    latenciaSucesso.add(res.timings.duration);
    valorCorreto = res.json('movimentoLiquidoCentavos') === ESPERADO;
  }

  corretasNoPrazo.add(res.status === 200 && valorCorreto && res.timings.duration <= 2000);
}
