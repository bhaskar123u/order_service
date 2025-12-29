import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
    vus: 100,          // concurrent users
    iterations: 200,   // total requests
};

export default function () {
    const url = 'http://host.docker.internal:9090/api/v1/orders/buy';

    const payload = JSON.stringify({
        userId: Math.floor(Math.random() * 10000) + 1,
        productId: 'IPHONE_15',
    });

    const params = {
        headers: {
            'Content-Type': 'application/json',
        },
    };

    const res = http.post(url, payload, params);

    check(res, {
        'status is 200 or 409': (r) =>
            r.status === 200 || r.status === 409,
    });

    sleep(0.1);
}
