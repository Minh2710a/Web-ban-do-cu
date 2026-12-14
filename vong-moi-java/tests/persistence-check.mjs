// Run against the restarted test server after api.test.mjs.
import assert from 'node:assert/strict';
const base = 'http://127.0.0.1:8081';
const response = await fetch(base + '/api/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: 'admin@vongmoi.vn', password: 'Admin@123' }) });
assert.equal(response.status, 200);
const cookie = response.headers.get('set-cookie').split(';')[0];
const admin = await (await fetch(base + '/api/admin', { headers: { Cookie: cookie } })).json();
assert.ok(admin.stats.completed >= 2, 'Completed trades must survive restart');
assert.ok(admin.users.some(u => u.name === 'Kiểm thử xác thực'), 'Registered user must survive restart');
assert.ok(admin.listings.some(l => l.status === 'sold'), 'Sold product status must survive restart');
assert.ok(admin.reports.some(r => r.status === 'dismissed'), 'Report resolution must survive restart');
const reviews = await (await fetch(base + '/api/reviews?user=minh')).json(); assert.ok(reviews.reviews.length >= 1, 'Review must survive restart');
const demoLogin = await fetch(base + '/api/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: 'demo@vongmoi.vn', password: 'Demo@123' }) });
assert.equal(demoLogin.status, 200);
const demoCookie = demoLogin.headers.get('set-cookie').split(';')[0];
const chatResponse = await fetch(base + '/api/conversations/demo-chat-minh/messages', { headers: { Cookie: demoCookie } });
assert.equal(chatResponse.status, 200);
const chat = await chatResponse.json();
assert.ok(chat.messages.some(m => m.text.includes('Demo database:')), 'Buyer message must survive restart');
assert.ok(chat.messages.some(m => m.text.includes('hai chiều đã được lưu bằng database')), 'Seller reply must survive restart');
await fetch(base + '/api/logout', { method: 'POST', headers: { Cookie: demoCookie, 'Content-Type': 'application/json' }, body: '{}' });
for (const asset of ['camera', 'chair', 'headphones', 'books', 'lamp', 'shoes', 'bicycle', 'plant', 'keyboard', 'backpack', 'ceramics']) {
  const image = await fetch(`${base}/assets/products/${asset}.svg`); assert.equal(image.status, 200); assert.match(image.headers.get('content-type'), /image\/svg\+xml/); assert.match(await image.text(), /^<svg/);
}
await fetch(base + '/api/logout', { method: 'POST', headers: { Cookie: cookie, 'Content-Type': 'application/json' }, body: '{}' });
console.log('PASS: users, listings, trades, reports, reviews and two-way chat survived restart; all 11 local SVG assets serve correctly.');
