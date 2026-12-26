const en = {
  locale: 'en',
  connecting: 'Connecting to the game…',
  mood: 'Mood',
  friendship: 'Friendship',
  place: 'Where',
  memories: 'Memories',
  quests: 'Quests',
  ask: 'Ask for a quest',
  thinking: 'Thinking…',
  noQuests: 'No quests right now.',
  accept: 'Accept',
  refuse: 'Refuse',
  another: 'Another one',
  abandon: 'Give up',
  proposed: 'New quest',
  progress: (done: string, total: string) => `${done} of ${total}`,
  reward: (friendship: string, reputation: string, experience: string) =>
    `Reward: +${friendship} friendship, +${reputation} reputation and +${experience} experience`,
  town: 'Village',
  reputation: 'Reputation',
  residents: 'Residents',
  beds: 'Free beds',
  prices: 'Prices',
  open: 'Accept new residents',
  close: 'Close to new residents',
  farTown: 'Too far away to count',
  since: (profession: string, day: string) => `${profession} · since day ${day}`,
  samePrices: 'Usual prices',
  reputationPrice: (percent: string) => `${percent} for your reputation`,
  goods: 'Scarce or plentiful goods',
  goodsHint: 'What is scarce costs more and sells for more. What is plentiful, the opposite.',
  conversation: 'Conversation',
  message: 'Say something…',
  send: 'Send',
  attended: 'AI listening',
  unattended: 'No AI: classic lines',
  noCompanion: 'You have no companion yet. In the game, walk up to a villager and give them a name.',
  gone: (name: string) => `${name} is gone, but the memories remain. Name another villager to bring them back.`,
  openFromGame: 'Open this page from the game: type /villagelink in the chat and click [Open the companion\'s page].',
  disconnected: 'No connection to the game. Is the world open?',
  response: (status: number) => `The game answered with error ${status}`,
  day: (day: string) => `Day ${day}`,
  position: (x: number, y: number, z: number, dimension: string) => `${x}, ${y}, ${z} · ${dimension}`,
  you: 'You',
  traitNames: { curious: 'curious', fearful: 'fearful', ambitious: 'ambitious', cheerful: 'cheerful', grumpy: 'grumpy' },
  moodNames: { hurt: 'Hurt', scared: 'Scared', happy: 'Happy', sleepy: 'Sleepy', gloomy: 'Gloomy', calm: 'Calm' },
  levelNames: { stranger: 'Stranger', acquaintance: 'Acquaintance', friend: 'Friend', best_friend: 'Best friend' },
};

const pt: typeof en = {
  locale: 'pt-BR',
  connecting: 'Conectando ao jogo…',
  mood: 'Humor',
  friendship: 'Amizade',
  place: 'Onde está',
  memories: 'Lembranças',
  quests: 'Missões',
  ask: 'Pedir uma missão',
  thinking: 'Pensando…',
  noQuests: 'Nenhuma missão no momento.',
  accept: 'Aceitar',
  refuse: 'Recusar',
  another: 'Pedir outra',
  abandon: 'Desistir',
  proposed: 'Nova missão',
  progress: (done, total) => `${done} de ${total}`,
  reward: (friendship, reputation, experience) =>
    `Recompensa: +${friendship} de amizade, +${reputation} de reputação e +${experience} de experiência`,
  town: 'Vila',
  reputation: 'Reputação',
  residents: 'Moradores',
  beds: 'Camas livres',
  prices: 'Preços',
  open: 'Receber moradores novos',
  close: 'Fechar a moradores novos',
  farTown: 'Longe demais para contar',
  since: (profession, day) => `${profession} · desde o dia ${day}`,
  samePrices: 'Preços de sempre',
  reputationPrice: (percent) => `${percent} pela sua reputação`,
  goods: 'Em falta ou sobrando',
  goodsHint: 'O que falta custa mais e é mais bem pago. O que sobra, o contrário.',
  conversation: 'Conversa',
  message: 'Diga alguma coisa…',
  send: 'Enviar',
  attended: 'IA ouvindo',
  unattended: 'Sem IA: falas clássicas',
  noCompanion: 'Você ainda não tem companheiro. No jogo, chegue perto de um aldeão e dê um nome a ele.',
  gone: (name) => `${name} se foi, mas as memórias ficaram. Dê nome a outro aldeão para trazê-las de volta.`,
  openFromGame: 'Abra esta página pelo jogo: digite /villagelink no chat e clique em [Abrir a página do companheiro].',
  disconnected: 'Sem conexão com o jogo. O mundo está aberto?',
  response: (status) => `O jogo respondeu com o erro ${status}`,
  day: (day) => `Dia ${day}`,
  position: (x, y, z, dimension) => `${x}, ${y}, ${z} · ${dimension}`,
  you: 'Você',
  traitNames: { curious: 'curiosidade', fearful: 'medo', ambitious: 'ambição', cheerful: 'alegria', grumpy: 'rabugice' },
  moodNames: { hurt: 'Magoado', scared: 'Assustado', happy: 'Feliz', sleepy: 'Com sono', gloomy: 'Abatido', calm: 'Tranquilo' },
  levelNames: { stranger: 'Desconhecido', acquaintance: 'Conhecido', friend: 'Amigo', best_friend: 'Melhor amigo' },
};

const LANGUAGE_KEY = 'villagelink-language';
const pick = (language: string) => (/^pt/i.test(language) ? pt : en);

/** No idioma do jogo, lembrado da última visita. Antes da primeira, no do navegador. */
export const text = pick(localStorage.getItem(LANGUAGE_KEY) ?? navigator.language);

/** Recarrega a página quando o idioma do jogo é outro. A chave de acesso continua na aba. */
export function followGame(language: string): void {
  localStorage.setItem(LANGUAGE_KEY, language);
  if (pick(language) !== text) location.reload();
}

export const number = (value: number) => value.toLocaleString(text.locale);

/** Uma mudança de preço, sempre com o sinal. */
export const change = (percent: number) =>
  (percent / 100).toLocaleString(text.locale, { style: 'percent', signDisplay: 'exceptZero' });

/** Preenche o que está em `data-text`, `data-label` e `data-placeholder` no HTML. */
export function translatePage(): void {
  document.documentElement.lang = text.locale;
  const fill = (name: string, set: (element: HTMLElement, value: string) => void) => {
    document.querySelectorAll<HTMLElement>(`[data-${name}]`).forEach((element) => {
      const value = text[element.dataset[name] as keyof typeof text];
      if (typeof value !== 'string') throw new Error(`No text for ${element.dataset[name]}`);
      set(element, value);
    });
  };
  fill('text', (element, value) => (element.textContent = value));
  fill('label', (element, value) => element.setAttribute('aria-label', value));
  fill('placeholder', (element, value) => ((element as HTMLInputElement).placeholder = value));
}
