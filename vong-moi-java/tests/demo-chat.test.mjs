import test from 'node:test';
import assert from 'node:assert/strict';

const base = 'http://127.0.0.1:8081';
const cookies = {};
async function call(who, path, body, expected = 200) {
  const response = await fetch(base + '/api/' + path, { method: body === undefined ? 'GET' : 'POST', headers: { ...(cookies[who] ? { Cookie: cookies[who] } : {}), ...(body === undefined ? {} : { 'Content-Type': 'application/json' }) }, body: body === undefined ? undefined : JSON.stringify(body) });
  const result = await response.json(); assert.equal(response.status, expected, result.error);
  if (response.headers.get('set-cookie')) cookies[who] = response.headers.get('set-cookie').split(';')[0];
  return result;
}
test('every sample seller can log in and has a private two-way demo conversation', async () => {
  const expected = { minh: ['p1', 'Minh Anh'], linh: ['p2', 'Linh Nguyễn'], nam: ['p3', 'Hoàng Nam'], demo: ['p10', 'Bạn mới'] };
  for (const [id, [listingId, name]] of Object.entries(expected)) {
    const { user } = await call(id, 'login', { email: id + '@vongmoi.vn', password: 'Demo@123' }); assert.equal(user.name, name);
    const mine = (await call(id, 'mine')).listings; assert.ok(mine.some(l => l.id === listingId && l.sellerId === id));
    const chatId = id === 'demo' ? 'demo-chat-balo' : 'demo-chat-' + id;
    const { conversation, messages } = await call(id, `conversations/${chatId}/messages`);
    assert.equal(conversation.sellerId, id); assert.equal(conversation.listingId, listingId);
    assert.ok(messages.some(m => m.senderId === conversation.buyerId)); assert.ok(messages.some(m => m.senderId === id));
    assert.ok(messages.length >= 4);
  }
  await call('linh', 'conversations/demo-chat-minh/messages', undefined, 403);
});
test('new chat messages reach both real account sessions and remain Unicode', async () => {
  const text = 'Demo database: Chào Minh Anh, mình muốn xem máy ảnh — ' + Date.now();
  await call('demo', 'conversations/demo-chat-minh/messages', { text });
  assert.equal((await call('minh', 'conversations/demo-chat-minh/messages')).messages.at(-1).text, text);
  const reply = 'Chào bạn! Tin nhắn hai chiều đã được lưu bằng database.';
  await call('minh', 'conversations/demo-chat-minh/messages', { text: reply });
  assert.equal((await call('demo', 'conversations/demo-chat-minh/messages')).messages.at(-1).text, reply);
});
