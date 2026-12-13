import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = 'http://host.docker.internal:8080';
const JSON_HEADER = { 'Content-Type': 'application/json' };

export const options = {
    stages: [
        { duration: '20s', target: 100 },
        { duration: '30s', target: 100 },
        { duration: '20s', target: 200 },
        { duration: '30s', target: 200 },
        { duration: '20s', target: 400 },
        { duration: '30s', target: 400 },
        { duration: '10s', target: 0 },
    ],
    thresholds: {
        http_req_failed: ['rate<0.01'],
        'http_req_duration{endpoint:list}': ['p(95)<500'],
        'http_req_duration{endpoint:dashboard}': ['p(95)<500'],
        'http_req_duration{endpoint:create}': ['p(95)<500'],
    },
};

function login(email, password) {
    const res = http.post(
        `${BASE}/api/auth/login`,
        JSON.stringify({ email: email, password: password }),
        { headers: JSON_HEADER }
    );
    check(res, { 'login ok': (r) => r.status === 200 });
    return res.json('token');
}

export function setup() {
    return {
        admin: login('admin@company.com', 'AdminPass123'),
        nimal: login('nimal@company.com', 'Password123'),
    };
}

export default function (data) {
    const roll = Math.random();

    if (roll < 0.7) {
        const res = http.get(`${BASE}/api/incidents?page=0&size=20`, {
            headers: { Authorization: `Bearer ${data.admin}` },
            tags: { endpoint: 'list' },
        });
        check(res, { 'list 200': (r) => r.status === 200 });
    } else if (roll < 0.9) {
        const res = http.get(`${BASE}/api/dashboard/stats`, {
            headers: { Authorization: `Bearer ${data.admin}` },
            tags: { endpoint: 'dashboard' },
        });
        check(res, { 'dashboard 200': (r) => r.status === 200 });
    } else {
        const res = http.post(
            `${BASE}/api/incidents`,
            JSON.stringify({
                title: `Stress test incident ${__VU}-${__ITER}`,
                description: 'Created by the stress test.',
                priority: 'LOW',
            }),
            {
                headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${data.nimal}` },
                tags: { endpoint: 'create' },
            }
        );
        check(res, { 'create 201': (r) => r.status === 201 });
    }

    sleep(0.1);
}