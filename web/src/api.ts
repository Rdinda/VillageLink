import { text } from './text';

export interface Memory {
  day: number;
  /** Já no idioma do jogo. */
  text: string;
}

export interface Line {
  /** Quem falou foi o jogador. */
  player: boolean;
  text: string;
  time: number;
}

export interface Quest {
  id: number;
  /** O nome dado pela IA ou, sem ela, o próprio objetivo. */
  title: string;
  /** Vazio quando já é o título. */
  objective: string;
  story: string;
  progress: number;
  /** Zero quando não há o que contar, como em uma visita. */
  count: number;
  friendship: number;
  reputation: number;
  experience: number;
}

export interface Quests {
  proposed: Quest | null;
  accepted: Quest[];
  canAsk: boolean;
  /** A IA está pensando em uma. */
  asked: boolean;
}

export type Decision = 'accept' | 'refuse' | 'another' | 'abandon';

export interface Companion {
  name: string;
  /** Falso quando ele se foi e espera outro aldeão. */
  present: boolean;
  profession: string;
  traits: (keyof typeof text.traitNames)[];
  mood: keyof typeof text.moodNames;
  friendship: number;
  level: keyof typeof text.levelNames;
  dimension: string;
  position: [number, number, number];
  quests: Quests;
  /** Da mais recente à mais antiga. */
  memories: Memory[];
  /** Da mais antiga à mais recente. */
  lines: Line[];
}

export interface Person {
  /** Vazio para quem nunca ganhou um nome. */
  name: string;
  profession: string;
  /** O dia em que chegou, ou -1 se já morava na vila. */
  day: number;
}

/** A vila em volta do companheiro. Os textos já vêm no idioma do jogo. */
export interface Town {
  reputation: number;
  level: string;
  /** Quanto a reputação muda os preços, em porcentagem. */
  price: number;
  /** Aceita moradores novos. */
  open: boolean;
  /** O que falta para chegar alguém. */
  next: string;
  beds: number;
  /** Nulo se a vila ainda não foi vista desde que o mundo abriu. */
  people: Person[] | null;
  /** Positivo é o que está em falta. */
  goods: { name: string; percent: number }[];
}

export interface Village {
  world: string;
  /** O idioma escolhido no jogo, como `pt_br`. */
  language: string;
  /** O dia do jogo. */
  today: number;
  /** Há uma IA ouvindo. */
  attended: boolean;
  companion: Companion | null;
  /** Nulo sem um companheiro presente. */
  town: Town | null;
}

/** A página não tem uma chave válida; é preciso abri-la pelo jogo. */
export class Unauthorized extends Error {}

/** O jogo respondeu, mas recusou o pedido. A mensagem explica o motivo. */
export class Rejected extends Error {}

const TOKEN_KEY = 'villagelink-token';

/** Troca o código do endereço pelo token, que fica só nesta aba. */
export async function openSession(): Promise<void> {
  const ticket = location.hash.slice(1);
  if (!ticket) return;
  history.replaceState(null, '', location.pathname);
  const response = await fetch('/api/session', { method: 'POST', body: ticket });
  if (response.ok) sessionStorage.setItem(TOKEN_KEY, (await response.json()).token);
}

async function send(path: string, init: RequestInit = {}): Promise<Response> {
  const token = sessionStorage.getItem(TOKEN_KEY);
  if (!token) throw new Unauthorized();
  const response = await fetch(`/api/${path}`, { ...init, headers: { Authorization: `Bearer ${token}` } });
  if (response.status === 401) throw new Unauthorized();
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    throw new Rejected(body.error ?? text.response(response.status));
  }
  return response;
}

export async function fetchVillage(): Promise<Village> {
  return (await send('village')).json();
}

export async function talk(message: string): Promise<void> {
  await send('talk', { method: 'POST', body: message });
}

export async function askQuest(): Promise<void> {
  await send('quest', { method: 'POST', body: 'ask' });
}

export async function decide(decision: Decision, id: number): Promise<void> {
  await send('quest', { method: 'POST', body: `${decision} ${id}` });
}

export async function setArrivals(open: boolean): Promise<void> {
  await send('arrivals', { method: 'POST', body: open ? 'open' : 'close' });
}
