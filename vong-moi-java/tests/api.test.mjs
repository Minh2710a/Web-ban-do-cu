import test from 'node:test';
import assert from 'node:assert/strict';

const base = process.env.TEST_URL || 'http://127.0.0.1:8081';
if (!/^http:\/\/(localhost|127\.0\.0\.1):8081$/.test(base)) throw new Error('Tests chỉ được chạy trên máy chủ riêng tại cổng 8081.');
const clients = { guest: '', buyer: '', seller: '', other: '', admin: '', registered: '' };
const png = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jB1sAAAAASUVORK5CYII=';
let listingId, conversationId, exchangeId, registeredId, reportId;
const suffix = Date.now();
async function request(who, path, body, expected = 200, extraHeaders = {}) {
  const response = await fetch(base + '/api/' + path, { method: body === undefined ? 'GET' : 'POST', headers: { ...(clients[who] ? { Cookie: clients[who] } : {}), ...(body === undefined ? {} : { 'Content-Type': 'application/json' }), ...extraHeaders }, body: body === undefined ? undefined : JSON.stringify(body) });
  const data = await response.json();
  assert.equal(response.status, expected, `${path}: ${JSON.stringify(data)}`);
  const cookie = response.headers.get('set-cookie'); if (cookie) clients[who] = cookie.split(';')[0];
  return data;
}
const listing = (overrides = {}) => ({ title: 'Máy ảnh kiểm thử ' + suffix, description: 'Sản phẩm thử nghiệm dùng riêng để kiểm tra luồng giao dịch và quyền truy cập.', category: 'electronics', condition: 95, price: 1500000, location: 'Hà Nội', mode: 'both', images: [png], ...overrides });

test('public catalog, static frontend and sensitive fields', async () => {
  const { listings } = await request('guest', 'listings'); assert.ok(listings.length >= 10); assert.ok(listings.every(l => l.status === 'approved'));
  const text = JSON.stringify(listings); for (const secret of ['password', 'verifyHash', 'verifyUntil', 'email']) assert.ok(!text.includes('"' + secret + '"'));
  await request('guest', 'listings/pending-demo', undefined, 404);
  const html = await fetch(base + '/'); assert.equal(html.status, 200); assert.match(await html.text(), /Đồ cũ với bạn/); assert.match(html.headers.get('content-security-policy'), /script-src 'self'/);
  for (const path of ['/app.js', '/styles.css', '/base.css', '/assets/favicon.svg']) assert.equal((await fetch(base + path)).status, 200);
  for (const path of ['/backend/src/main/java/vn/vongmoi/DemoApplication.java', '/database/json/store.json', '/database/config/postgresql.local.properties', '/db/changelog/db.changelog-master.xml', '/tools/generate-art.mjs', '/README.md']) {
    assert.equal((await fetch(base + path)).status, 404);
  }
});
test('authentication and role boundary', async () => {
  await request('guest', 'listings', listing(), 401); await request('guest', 'admin', undefined, 401);
  await request('buyer', 'login', { email: 'demo@vongmoi.vn', password: 'incorrect' }, 401);
  for (const [who, email, password] of [['buyer', 'demo', 'Demo@123'], ['seller', 'minh', 'Demo@123'], ['other', 'linh', 'Demo@123'], ['admin', 'admin', 'Admin@123']]) await request(who, 'login', { email: email + '@vongmoi.vn', password });
  await request('buyer', 'admin', undefined, 403); await request('buyer', 'admin/listings/pending-demo', { status: 'approved' }, 403);
  await request('buyer', 'reports', { listingId: 'p1', reason: 'Cross site request' }, 403, { Origin: 'https://evil.example' });
});
test('registration, verification, duplicate prevention and session', async () => {
  const email = `test-${suffix}@example.com`; const registration = await request('registered', 'register', { name: 'Kiểm thử xác thực', email, password: 'Verify@123' });
  assert.match(registration.developmentCode, /^\d{6}$/);
  await request('registered', 'register', { name: 'Trùng email', email, password: 'Verify@123' }, 409);
  await request('registered', 'login', { email, password: 'Verify@123' }, 403);
  const wrongCode = registration.developmentCode === '000000' ? '111111' : '000000';
  await request('registered', 'verify', { email, code: wrongCode }, 400);
  const result = await request('registered', 'verify', { email, code: registration.developmentCode }); registeredId = result.user.id; assert.equal(result.user.verified, true);
  assert.equal((await request('registered', 'me')).user.id, registeredId);
  await request('registered', 'verify', { email, code: registration.developmentCode }, 400);
});
test('listing validation, pending moderation, rejection and approval', async () => {
  await request('seller', 'listings', listing({ price: -1 }), 400);
  await request('seller', 'listings', listing({ condition: 100.1 }), 400);
  await request('seller', 'listings', listing({ images: ['data:image/svg+xml;base64,PHN2Zz4='] }), 400);
  await request('seller', 'listings', listing({ images: [] }), 400);
  const created = await request('seller', 'listings', listing()); listingId = created.listing.id; assert.equal(created.listing.status, 'pending');
  await request('guest', `listings/${listingId}`, undefined, 404); assert.equal((await request('seller', `listings/${listingId}`)).listing.status, 'pending');
  await request('admin', `admin/listings/${listingId}`, { status: 'rejected', reason: 'Ảnh cần kiểm tra lại' });
  assert.equal((await request('seller', 'mine')).listings.find(l => l.id === listingId).reason, 'Ảnh cần kiểm tra lại');
  await request('admin', `admin/listings/${listingId}`, { status: 'approved' }); assert.equal((await request('guest', `listings/${listingId}`)).listing.status, 'approved');
  // Validation fails after the in-memory status is changed: the entire write must roll back.
  await request('admin', `admin/listings/${listingId}`, { status: 'rejected', reason: 'x' }, 400);
  assert.equal((await request('guest', `listings/${listingId}`)).listing.status, 'approved');
});
test('favorites are scoped to their owner', async () => {
  assert.equal((await request('buyer', 'favorites/' + listingId, {})).saved, true);
  assert.ok((await request('buyer', 'favorites')).ids.includes(listingId)); assert.ok(!(await request('other', 'favorites')).ids.includes(listingId));
  assert.equal((await request('buyer', 'favorites/' + listingId, {})).saved, false);
});
test('private messaging, duplicate conversations and authorization', async () => {
  await request('seller', 'conversations', { listingId }, 400);
  const { conversation } = await request('buyer', 'conversations', { listingId }); conversationId = conversation.id;
  assert.equal((await request('buyer', 'conversations', { listingId })).conversation.id, conversationId);
  await request('other', `conversations/${conversationId}/messages`, undefined, 403);
  await request('other', `conversations/${conversationId}/messages`, { text: 'Không được phép' }, 403);
  const text = '<script>alert("x")</script> Xin chào người bán!';
  await request('buyer', `conversations/${conversationId}/messages`, { text });
  assert.equal((await request('seller', `conversations/${conversationId}/messages`)).messages.at(-1).text, text);
  await request('seller', `conversations/${conversationId}/messages`, { text: 'Máy ảnh vẫn còn bạn nhé.' });
});
test('community reports and admin resolution', async () => {
  await request('buyer', 'reports', { listingId, reason: 'Kiểm thử quy trình báo cáo cộng đồng' });
  await request('buyer', 'reports', { listingId, reason: 'Báo cáo lặp lại không được chấp nhận' }, 409);
  const report = (await request('admin', 'admin')).reports.find(r => r.listingId === listingId); reportId = report.id;
  await request('buyer', 'admin/reports/' + reportId, { status: 'resolved' }, 403);
  await request('admin', 'admin/reports/' + reportId, { status: 'dismissed' });
});
test('seller confirms transaction and buyer reviews exactly once', async () => {
  await request('buyer', 'reviews', { conversationId, rating: 5, comment: 'Chưa giao dịch' }, 403);
  await request('buyer', `conversations/${conversationId}/complete`, {}, 403);
  await request('seller', `conversations/${conversationId}/complete`, {});
  await request('seller', `conversations/${conversationId}/complete`, {}, 409);
  await request('guest', `listings/${listingId}`, undefined, 404);
  await request('other', 'reviews', { conversationId, rating: 5, comment: 'Không phải người mua' }, 403);
  await request('buyer', 'reviews', { conversationId, rating: 6, comment: 'Điểm không hợp lệ' }, 400);
  await request('buyer', 'reviews', { conversationId, rating: 5, comment: 'Người bán thân thiện, đúng mô tả.' });
  await request('buyer', 'reviews', { conversationId, rating: 4, comment: 'Đánh giá lần hai' }, 409);
  assert.ok((await request('guest', 'reviews?user=minh')).reviews.some(r => r.conversationId === conversationId));
});
test('exchange requires owned approved listing and completes both products', async () => {
  const target = (await request('seller', 'listings', listing({ title: 'Món đồ trao đổi kiểm thử ' + suffix }))).listing.id;
  const offer = (await request('buyer', 'listings', listing({ title: 'Món đồ đề nghị đổi ' + suffix, mode: 'exchange', price: 0 }))).listing.id;
  await request('admin', 'admin/listings/' + target, { status: 'approved' });
  await request('buyer', 'conversations', { listingId: target, offerId: 'p5' }, 400);
  await request('buyer', 'conversations', { listingId: target, offerId: offer }, 400);
  await request('admin', 'admin/listings/' + offer, { status: 'approved' });
  exchangeId = (await request('buyer', 'conversations', { listingId: target, offerId: offer })).conversation.id;
  await request('seller', `conversations/${exchangeId}/complete`, {});
  assert.equal((await request('seller', 'mine')).listings.find(l => l.id === target).status, 'sold');
  assert.equal((await request('buyer', 'mine')).listings.find(l => l.id === offer).status, 'sold');
});
test('blocked users lose sessions and login access, admins cannot be blocked', async () => {
  await request('admin', 'admin/users/admin', { blocked: true }, 400);
  await request('admin', 'admin/users/' + registeredId, { blocked: true });
  assert.equal((await request('registered', 'me')).user, null);
  await request('registered', 'mine', undefined, 401);
  await request('registered', 'login', { email: `test-${suffix}@example.com`, password: 'Verify@123' }, 403);
  await request('admin', 'admin/users/' + registeredId, { blocked: false });
  await request('registered', 'login', { email: `test-${suffix}@example.com`, password: 'Verify@123' });
  await request('registered', 'logout', {}); assert.equal((await request('registered', 'me')).user, null);
});
test('stats use actual completed trades and no invented revenue', async () => {
  const { stats } = await request('admin', 'admin'); assert.ok(stats.completed >= 2); assert.equal(stats.revenue, 0);
  const final = await request('guest', 'listings'); assert.ok(!final.listings.some(l => l.id === listingId));
});
