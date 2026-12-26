import './style.css';
import { type Companion, fetchVillage, openSession, Rejected, talk, Unauthorized, type Village } from './api';
import { followGame, number, text, translatePage } from './text';

const REFRESH_MILLIS = 2000;

const find = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;
const set = (id: string, value: string) => (find(id).textContent = value);

const status = find('status');
const form = find<HTMLFormElement>('form');
const message = find<HTMLInputElement>('message');
const send = form.querySelector('button')!;

/** O que já está desenhado, para não refazer as listas nem perder a rolagem a cada consulta. */
let shown = '';

function show(village: Village): void {
  followGame(village.language);
  const { companion } = village;
  set('world', village.world);
  set('attended', companion ? (village.attended ? text.attended : text.unattended) : '');
  find('companion').hidden = !companion;
  status.textContent = !companion ? text.noCompanion : companion.present ? '' : text.gone(companion.name);
  if (!companion) return;
  message.disabled = send.disabled = !companion.present;
  const current = JSON.stringify(companion);
  if (current !== shown) {
    shown = current;
    showCompanion(companion);
  }
}

function showCompanion(companion: Companion): void {
  set('name', companion.name);
  set('profession', companion.profession);
  set('traits', companion.traits.map((trait) => text.traitNames[trait]).join(' · '));
  set('mood', text.moodNames[companion.mood]);
  set('level', `${text.levelNames[companion.level]} (${number(companion.friendship)})`);
  find<HTMLMeterElement>('friendship').value = companion.friendship;
  set('place', text.position(...companion.position, companion.dimension.replace(/^minecraft:/, '')));

  find('memories').replaceChildren(
    ...companion.memories.map((memory) => entry(text.day(number(memory.day)), memory.text)),
  );

  const lines = find('lines');
  const atEnd = lines.scrollHeight - lines.scrollTop - lines.clientHeight < 40;
  lines.replaceChildren(
    ...companion.lines.map((line) => {
      const item = entry(line.player ? text.you : companion.name, line.text);
      item.className = line.player ? 'player' : '';
      item.title = new Date(line.time).toLocaleString(text.locale);
      return item;
    }),
  );
  if (atEnd) lines.scrollTop = lines.scrollHeight;
}

/** Sempre como texto: nada do que o jogador ou a IA escrevem vira HTML. */
function entry(label: string, content: string): HTMLLIElement {
  const item = document.createElement('li');
  const small = document.createElement('small');
  small.textContent = label;
  item.append(small, content);
  return item;
}

function fail(error: unknown): void {
  status.textContent =
    error instanceof Unauthorized ? text.openFromGame : error instanceof Rejected ? error.message : text.disconnected;
}

async function refresh(): Promise<void> {
  try {
    show(await fetchVillage());
  } catch (error) {
    fail(error);
  }
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const content = message.value.trim();
  if (!content) return;
  send.disabled = true;
  try {
    await talk(content);
    message.value = '';
    await refresh();
    find('lines').scrollTop = find('lines').scrollHeight;
  } catch (error) {
    fail(error);
  } finally {
    send.disabled = false;
  }
});

translatePage();
await openSession().catch(() => {});
while (true) {
  await refresh();
  await new Promise((resolve) => setTimeout(resolve, REFRESH_MILLIS));
}
