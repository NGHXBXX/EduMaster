'use strict';

/* ============================================================
 * EduMaster 工作台前端
 *  - 生成：教学设计、试卷、随堂题
 *  - 结果可直接编辑（编辑后导出/复制用编辑后的内容）
 *  - 图形：模型输出的 ```svg 代码块渲染为矢量图（做过安全过滤）
 *  - 课堂模式：大屏展示 + 多彩笔迹批注 + 撤销/清空/打印
 * ============================================================ */

const byId = (id) => document.getElementById(id);

const TYPE_NAME = { lesson: '教学设计', exam: '试卷', questions: '随堂题' };

const state = {
  generated: null, // { title, questions, answers, content }
  editing: false,
  classroomEdition: 'student', // student | teacher
  pen: { tool: 'pen', color: '#111827', width: 4, strokes: [], current: null },
};

/* ---------------- 通用 ---------------- */
async function api(path, options = {}) {
  const response = await fetch(path, { headers: { 'Content-Type': 'application/json' }, ...options });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.message || `请求失败（${response.status}）`);
  return data;
}

function setLoginError(message) {
  const el = byId('login-error');
  if (el) el.textContent = message || '';
}

/* ---------------- 图形：```svg 代码块 → 矢量图 ---------------- */
const SVG_BLOCK = /```svg[^\n]*\r?\n([\s\S]*?)```/gi;

// 只保留“画图需要”的元素与属性，去掉脚本、外链、事件处理器
function sanitizeSvg(source) {
  let doc;
  try {
    doc = new DOMParser().parseFromString(source.trim(), 'image/svg+xml');
  } catch (error) {
    return null;
  }
  if (doc.querySelector('parsererror')) return null;
  const root = doc.documentElement;
  if (!root || root.tagName.toLowerCase() !== 'svg') return null;

  doc.querySelectorAll('script,foreignObject,iframe,object,embed,style,animate,set').forEach((n) => n.remove());
  doc.querySelectorAll('*').forEach((node) => {
    [...node.attributes].forEach((attr) => {
      const name = attr.name.toLowerCase();
      const value = attr.value.trim().toLowerCase();
      if (name.startsWith('on')) {
        node.removeAttribute(attr.name);
      } else if ((name === 'href' || name === 'xlink:href' || name === 'src')
        && (value.startsWith('javascript:') || value.startsWith('data:text/html'))) {
        node.removeAttribute(attr.name);
      }
    });
  });

  if (!root.getAttribute('viewBox')) root.setAttribute('viewBox', '0 0 640 400');
  root.removeAttribute('width');
  root.removeAttribute('height');
  root.setAttribute('preserveAspectRatio', 'xMidYMid meet');
  root.setAttribute('role', 'img');
  return document.importNode(root, true);
}

function appendText(container, chunk) {
  if (!chunk) return;
  container.appendChild(document.createTextNode(chunk));
}

function renderRich(container, text) {
  container.textContent = '';
  const source = String(text || '');
  let lastIndex = 0;
  let match;
  SVG_BLOCK.lastIndex = 0;
  while ((match = SVG_BLOCK.exec(source)) !== null) {
    appendText(container, source.slice(lastIndex, match.index));
    const figure = document.createElement('figure');
    figure.className = 'svg-figure';
    const svg = sanitizeSvg(match[1]);
    if (svg) {
      figure.appendChild(svg);
    } else {
      const broken = document.createElement('div');
      broken.className = 'svg-broken';
      broken.textContent = '（图形解析失败，已按原文显示）\n' + match[1].trim();
      figure.appendChild(broken);
    }
    container.appendChild(figure);
    lastIndex = match.index + match[0].length;
  }
  appendText(container, source.slice(lastIndex));
}

/* ---------------- 结果区：渲染与就地编辑 ---------------- */
function joinContent() {
  if (!state.generated) return '';
  const questions = state.generated.questions.trim();
  const answers = state.generated.answers.trim();
  return answers ? `${questions}\n\n${answers}` : questions;
}

function renderResult() {
  const generated = state.generated;
  if (!generated) return;

  if (state.editing) {
    byId('result-editor').value = generated.questions;
    byId('answers-editor').value = generated.answers;
  } else {
    renderRich(byId('result-view'), generated.questions || '（无内容）');
    renderRich(byId('answers-view'), generated.answers || '');
  }

  const hasAnswers = Boolean(generated.answers && generated.answers.trim());
  byId('answer-box').hidden = !hasAnswers || state.editing;
  byId('result-editor').hidden = !state.editing;
  byId('answers-editor').hidden = !state.editing;
  byId('result-view').hidden = state.editing;
  byId('result-view').classList.remove('result-empty', 'loading');
  byId('edit-toggle').textContent = state.editing ? '完成编辑' : '编辑';
}

function setEditing(next) {
  if (!state.generated) return;
  if (next) {
    state.editing = true;
    renderResult();
    byId('result-editor').focus();
  } else {
    state.generated.questions = byId('result-editor').value;
    state.generated.answers = byId('answers-editor').value;
    state.generated.content = joinContent();
    state.editing = false;
    renderResult();
  }
}

function refreshResultTitle() {
  const title = state.generated ? state.generated.title : '教学内容';
  document.title = `${title} - EduMaster`;
}

function enableResultActions(enabled) {
  ['download', 'edit-toggle', 'classroom'].forEach((id) => {
    byId(id).disabled = !enabled;
  });
  byId('copy').disabled = false;
}

/* ---------------- 登录 / 退出 ---------------- */
if (byId('login-form')) {
  byId('login-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    setLoginError('');
    try {
      const payload = Object.fromEntries(new FormData(event.target));
      await api('/api/auth/login', { method: 'POST', body: JSON.stringify(payload) });
      location.href = '/app.html';
    } catch (error) {
      setLoginError(error.message);
    }
  });
}

if (byId('logout')) {
  byId('logout').addEventListener('click', async () => {
    try { await fetch('/api/auth/logout', { method: 'POST' }); } catch (error) { /* 忽略 */ }
    location.href = '/';
  });
}

/* ---------------- 生成 ---------------- */
if (byId('generate-form')) {
  enableResultActions(false);
  byId('copy').disabled = true;

  byId('generate-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.target;
    const button = byId('generate-button');
    // 用 elements.namedItem 取字段，兼容性好于 form.xxx 命名属性访问
    const field = (name) => {
      const element = form.elements.namedItem(name);
      return element ? element.value : '';
    };
    const typeName = TYPE_NAME[field('type')] || '内容';
    const view = byId('result-view');

    if (state.editing) setEditing(false);
    button.disabled = true;
    button.textContent = `${typeName}生成中……`;
    enableResultActions(false);
    byId('copy').disabled = true;
    byId('answer-box').hidden = true;
    byId('result-editor').hidden = true;
    byId('answers-editor').hidden = true;
    view.hidden = false;
    view.textContent = state.editing ? '' : `${typeName}生成中，通常需要 10～30 秒……`;
    state.generated = null;

    try {
      const payload = {
        subject: field('subject'),
        textbook: field('textbook'),
        grade: field('grade'),
        topic: field('topic'),
        objective: field('objective'),
        type: field('type'),
      };
      const data = await api('/api/generations', { method: 'POST', body: JSON.stringify(payload) });
      state.generated = {
        title: `${field('grade')}${field('subject')}-${field('topic')}-${typeName}`,
        questions: data.questions || '',
        answers: data.answers || '',
        content: data.content || '',
      };
      renderResult();
      refreshResultTitle();
      enableResultActions(true);
    } catch (error) {
      view.textContent = `生成失败：${error.message}`;
      enableResultActions(false);
      byId('copy').disabled = true;
    } finally {
      button.disabled = false;
      button.textContent = '开始生成';
    }
  });
}

/* ---------------- 编辑：输入即同步到导出内容 ---------------- */
function syncEditingInput() {
  if (!state.generated) return;
  state.generated.questions = byId('result-editor').value;
  state.generated.answers = byId('answers-editor').value;
  state.generated.content = joinContent();
}

if (byId('result-editor')) {
  byId('result-editor').addEventListener('input', syncEditingInput);
  byId('answers-editor').addEventListener('input', syncEditingInput);
}

if (byId('edit-toggle')) {
  byId('edit-toggle').addEventListener('click', () => setEditing(!state.editing));
}

/* ---------------- 导出 ---------------- */
const FORMAT_EXT = { MARKDOWN: 'md', HTML: 'html', PDF: 'pdf', DOC: 'docx', EXCEL: 'xlsx' };

if (byId('download')) {
  byId('download').addEventListener('click', async () => {
    if (!state.generated) return;
    if (state.editing) {
      // 导出前先落地编辑内容，避免用户忘记点“完成编辑”
      state.generated.questions = byId('result-editor').value;
      state.generated.answers = byId('answers-editor').value;
      state.generated.content = joinContent();
    }
    const button = byId('download');
    const format = byId('export-format').value;
    const teacher = byId('export-edition').value === 'teacher';
    const title = `${state.generated.title}-${teacher ? '教师版' : '学生版'}`;
    const content = teacher ? state.generated.content : state.generated.questions;

    button.disabled = true;
    button.textContent = '导出中……';
    try {
      const response = await fetch('/api/exports', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ content, title, format }),
      });
      if (!response.ok) throw new Error((await response.json()).message || '导出失败');
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `${title}.${FORMAT_EXT[format] || 'txt'}`;
      link.click();
      URL.revokeObjectURL(url);
    } catch (error) {
      alert(error.message);
    } finally {
      button.disabled = false;
      button.textContent = '下载';
    }
  });
}

if (byId('copy')) {
  byId('copy').addEventListener('click', async () => {
    if (!state.generated) return;
    const text = byId('export-edition').value === 'teacher'
      ? state.generated.content
      : state.generated.questions;
    try {
      await navigator.clipboard.writeText(text);
      byId('copy').textContent = '已复制';
      setTimeout(() => { byId('copy').textContent = '复制'; }, 1200);
    } catch (error) {
      alert('复制失败，请手动选择文本复制');
    }
  });
}

/* ============================================================
 * 课堂模式：大屏展示 + 批注
 * ============================================================ */
const penLayer = byId('pen-layer');
let penCtx = null;

function classroomVisible() {
  const overlay = byId('classroom-overlay');
  return Boolean(overlay) && !overlay.hidden;
}

function classroomSource() {
  if (!state.generated) return '';
  return state.classroomEdition === 'teacher' ? state.generated.content : state.generated.questions;
}

function resizePenLayer() {
  if (!penLayer) return;
  const sheet = document.querySelector('.classroom-sheet');
  if (!sheet) return;
  const dpr = window.devicePixelRatio || 1;
  const width = Math.max(sheet.clientWidth, 320);
  const height = Math.max(sheet.scrollHeight, 480);
  penLayer.style.width = `${width}px`;
  penLayer.style.height = `${height}px`;
  penLayer.width = Math.round(width * dpr);
  penLayer.height = Math.round(height * dpr);
  penCtx = penLayer.getContext('2d');
  penCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
  redrawPen();
}

function drawStroke(stroke) {
  if (!penCtx || !stroke.points.length) return;
  penCtx.save();
  penCtx.globalCompositeOperation = stroke.eraser ? 'destination-out' : 'source-over';
  penCtx.strokeStyle = stroke.color;
  penCtx.lineWidth = stroke.width;
  penCtx.lineCap = 'round';
  penCtx.lineJoin = 'round';
  penCtx.beginPath();
  stroke.points.forEach((point, index) => {
    if (index === 0) penCtx.moveTo(point.x, point.y);
    else penCtx.lineTo(point.x, point.y);
  });
  if (stroke.points.length === 1) {
    const point = stroke.points[0];
    penCtx.lineTo(point.x + 0.1, point.y + 0.1);
  }
  penCtx.stroke();
  penCtx.restore();
}

function redrawPen() {
  if (!penCtx) return;
  penCtx.clearRect(0, 0, penLayer.width, penLayer.height);
  state.pen.strokes.forEach(drawStroke);
}

function pointFromEvent(event) {
  const rect = penLayer.getBoundingClientRect();
  return { x: event.clientX - rect.left, y: event.clientY - rect.top };
}

function updateUndoState() {
  const undo = byId('pen-undo');
  if (undo) undo.disabled = state.pen.strokes.length === 0;
}

function setTool(tool) {
  state.pen.tool = tool;
  ['mode-pen', 'mode-move', 'mode-eraser'].forEach((id) => byId(id).classList.remove('active'));
  byId(tool === 'pen' ? 'mode-pen' : tool === 'move' ? 'mode-move' : 'mode-eraser').classList.add('active');
  penLayer.classList.toggle('move-mode', tool === 'move');
  penLayer.classList.toggle('eraser-mode', tool === 'eraser');
}

if (penLayer) {
  penLayer.addEventListener('pointerdown', (event) => {
    if (state.pen.tool === 'move') return;
    event.preventDefault();
    penLayer.setPointerCapture(event.pointerId);
    const eraser = state.pen.tool === 'eraser';
    const stroke = {
      color: state.pen.color,
      width: eraser ? state.pen.width * 4 : state.pen.width,
      eraser,
      points: [pointFromEvent(event)],
    };
    state.pen.current = stroke;
    state.pen.strokes.push(stroke);
    drawStroke(stroke);
    updateUndoState();
  });

  penLayer.addEventListener('pointermove', (event) => {
    const stroke = state.pen.current;
    if (!stroke) return;
    event.preventDefault();
    const point = pointFromEvent(event);
    const last = stroke.points[stroke.points.length - 1];
    if (Math.abs(point.x - last.x) < 1.2 && Math.abs(point.y - last.y) < 1.2) return;
    stroke.points.push(point);
    drawStroke(stroke);
  });

  const endStroke = () => { state.pen.current = null; };
  penLayer.addEventListener('pointerup', endStroke);
  penLayer.addEventListener('pointercancel', endStroke);
}

document.querySelectorAll('.swatch').forEach((button) => {
  button.addEventListener('click', () => {
    state.pen.color = button.dataset.color;
    document.querySelectorAll('.swatch').forEach((item) => item.classList.remove('active'));
    button.classList.add('active');
    if (state.pen.tool === 'eraser') setTool('pen');
  });
});

document.querySelectorAll('.width-btn').forEach((button) => {
  button.addEventListener('click', () => {
    state.pen.width = Number(button.dataset.width);
    document.querySelectorAll('.width-btn').forEach((item) => item.classList.remove('active'));
    button.classList.add('active');
  });
});

if (byId('mode-pen')) byId('mode-pen').addEventListener('click', () => setTool('pen'));
if (byId('mode-move')) byId('mode-move').addEventListener('click', () => setTool('move'));
if (byId('mode-eraser')) byId('mode-eraser').addEventListener('click', () => setTool('eraser'));

if (byId('pen-undo')) {
  byId('pen-undo').addEventListener('click', () => {
    state.pen.strokes.pop();
    redrawPen();
    updateUndoState();
  });
}

if (byId('pen-clear')) {
  byId('pen-clear').addEventListener('click', () => {
    if (!state.pen.strokes.length) return;
    if (!confirm('清空所有批注？')) return;
    state.pen.strokes = [];
    redrawPen();
    updateUndoState();
  });
}

if (byId('pen-print')) {
  byId('pen-print').addEventListener('click', () => {
    window.print(); // 浏览器「另存为 PDF」即可保存带批注的画面
  });
}

function enterClassroom() {
  if (!state.generated) return;
  state.pen.strokes = [];
  state.pen.current = null;
  byId('classroom-overlay').hidden = false;
  document.body.style.overflow = 'hidden';
  renderRich(byId('classroom-content'), classroomSource());
  byId('classroom-edition').textContent = state.classroomEdition === 'teacher' ? '当前：教师版（含答案）' : '当前：学生版（无答案）';
  requestAnimationFrame(() => {
    resizePenLayer();
    updateUndoState();
    setTool('pen');
  });
}

function exitClassroom() {
  byId('classroom-overlay').hidden = true;
  document.body.style.overflow = '';
}

if (byId('classroom')) byId('classroom').addEventListener('click', enterClassroom);
if (byId('classroom-exit')) byId('classroom-exit').addEventListener('click', exitClassroom);
if (byId('classroom-edition')) {
  byId('classroom-edition').addEventListener('click', () => {
    state.classroomEdition = state.classroomEdition === 'teacher' ? 'student' : 'teacher';
    byId('classroom-edition').textContent = state.classroomEdition === 'teacher' ? '当前：教师版（含答案）' : '当前：学生版（无答案）';
    state.pen.strokes = [];
    renderRich(byId('classroom-content'), classroomSource());
    requestAnimationFrame(() => { resizePenLayer(); updateUndoState(); });
  });
}

window.addEventListener('resize', () => {
  if (classroomVisible()) resizePenLayer();
});

document.addEventListener('keydown', (event) => {
  if (!classroomVisible()) return;
  if (event.key === 'Escape') { exitClassroom(); return; }
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'z') {
    event.preventDefault();
    byId('pen-undo').click();
  }
});
