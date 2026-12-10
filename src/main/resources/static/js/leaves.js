// Falling leaves, shared by every page (the React app and the server-rendered ones).
// Leaves drift down, slowly collect in a heap at the end of the page, and blow away when the pointer comes near.
// Nothing here takes clicks, and it stays off for people who ask for reduced motion.
(function () {
    if (window.gmuLeaves) return;
    window.gmuLeaves = true;

    const reduce = window.matchMedia('(prefers-reduced-motion: reduce)');
    const phone = window.matchMedia('(max-width: 720px)');
    const TINTS = ['rgba(198,162,88,.85)', 'rgba(140,74,78,.55)', 'rgba(214,150,120,.75)', 'rgba(224,186,110,.8)', 'rgba(170,100,90,.6)'];
    const STORE = 'gmu-leaf-pile';
    const COL = 16;        // width of one slice of the heap
    const REACH = 130;     // how close the pointer gets before a leaf blows away

    let back, front, pile, bg, fg, pg, images, W = 0, H = 0, tall = 0, ground = 0, heap = [], falling = [], resting = [];
    let raf = 0, last = 0, dirty = true;
    const pointer = { x: -999, y: -999, vx: 0, vy: 0, at: 0, on: false };
    const rand = (a, b) => a + Math.random() * (b - a);

    const lift0 = () => (phone.matches ? 62 : 2);                  // phones: stay clear of the tab bar
    const maxHeap = () => (phone.matches ? 34 : 90);
    const maxResting = () => Math.round(phone.matches ? W / 9 : Math.min(200, Math.max(60, W / 9)));
    const maxFalling = () => Math.round(Math.min(30, Math.max(12, W / 70)));

    function leafImage(color) {
        const c = document.createElement('canvas');
        c.width = 128; c.height = 128;                     // drawn at twice the size so big leaves stay sharp
        const g = c.getContext('2d');
        g.scale(2, 2);
        g.translate(32, 32);
        g.rotate(Math.PI / 5);
        g.fillStyle = color;
        g.beginPath();
        g.moveTo(0, -27);
        g.quadraticCurveTo(22, -5, 0, 27);
        g.quadraticCurveTo(-22, -5, 0, -27);
        g.fill();
        g.strokeStyle = 'rgba(255,255,255,.45)';
        g.lineWidth = 1.2;
        g.beginPath(); g.moveTo(0, -22); g.lineTo(0, 24); g.stroke();
        return c;
    }

    function newLeaf(anywhere) {
        return {
            x: rand(0, W), y: anywhere ? rand(-40, H * .75) : rand(-120, -40),
            vx: 0, vy: rand(30, 60), fall: rand(38, 88), wind: rand(-14, 40),
            size: rand(34, 58) * (phone.matches ? .7 : 1), tint: (Math.random() * TINTS.length) | 0,
            rot: rand(0, 6.28), vr: rand(-1.1, 1.1), phase: rand(0, 6.28), freq: rand(.7, 1.5),
            gust: 0                                             // above 0 while recently blown
        };
    }

    const column = x => Math.max(0, Math.min(heap.length - 1, (x / COL) | 0));

    /** Put a leaf on the heap, letting it slide into the lowest slice next to where it came down. */
    function settle(l) {
        const here = column(l.x);
        let best = here;
        for (let i = Math.max(0, here - 2); i <= Math.min(heap.length - 1, here + 2); i++) {
            if (heap[i] < heap[best] - 3) best = i;
        }
        l.x += (best - here) * COL;
        l.col = best;
        l.up = Math.min(heap[best], maxHeap());                 // height above the floor
        l.add = l.up < maxHeap() ? l.size * .22 : 0;
        heap[best] += l.add;
        l.vx = l.vy = l.gust = 0;
        resting.push(l);
        while (resting.length > maxResting()) lift(0);          // oldest leaf makes room
        dirty = true;
    }

    /** Take a leaf off the heap. */
    function lift(i) {
        const l = resting.splice(i, 1)[0];
        heap[l.col] = Math.max(0, heap[l.col] - l.add);
        dirty = true;
        return l;
    }

    /** Push on a leaf if the pointer is close: away from it, and along the way it is moving. */
    function blow(l, y, dt) {
        if (!pointer.on) return false;
        const dx = l.x - pointer.x, dy = y - pointer.y, d = Math.hypot(dx, dy);
        if (d >= REACH) return false;
        const near = 1 - d / REACH, push = near * near * 3200 * dt;
        l.vx += (dx / (d || 1)) * push + pointer.vx * near * dt * 5;
        l.vy += (dy / (d || 1)) * push + pointer.vy * near * dt * 3 - near * 520 * dt;
        l.vr += rand(-14, 14) * near * dt;
        l.gust = 1;
        return true;
    }

    function step(dt, t) {
        // heaped leaves the pointer reaches go back into the air
        for (let i = resting.length - 1; i >= 0; i--) {
            const l = resting[i], y = ground - l.up - l.size * .2;
            if (pointer.on && Math.hypot(l.x - pointer.x, y - pointer.y) < REACH * .8) {
                lift(i);
                l.y = y - 2; l.vy = -rand(60, 170); l.vr = rand(-5, 5);
                blow(l, y, .05);
                l.gust = 1;
                falling.push(l);
            }
        }
        for (let i = falling.length - 1; i >= 0; i--) {
            const l = falling[i];
            blow(l, l.y, dt);
            // ease back to a gentle drift: wind and sway sideways, a steady fall downwards
            const sway = Math.sin(t * l.freq + l.phase) * 34;
            const ease = Math.min(1, dt * (l.gust > 0 ? 1.4 : 2.2));
            l.vx += (l.wind + sway - l.vx) * ease;
            l.vy += (l.fall - l.vy) * ease;
            l.vr += (Math.sign(l.vr || 1) * .7 - l.vr) * Math.min(1, dt * .8);
            l.x += l.vx * dt; l.y += l.vy * dt; l.rot += l.vr * dt;
            l.gust = Math.max(0, l.gust - dt * .7);
            if (l.x < -30) l.x = W + 30; else if (l.x > W + 30) l.x = -30;
            // It lands on the heap if the end of the page is on screen. Otherwise it drops out of
            // sight and joins the heap down there, ready for when you scroll to it.
            const landed = l.vy > 0 && l.y + l.size * .2 >= ground - Math.min(heap[column(l.x)], maxHeap());
            if (landed || (l.vy > 0 && l.y > H + 30)) {
                falling.splice(i, 1);
                settle(l);
            }
        }
        let fresh = 0;
        for (const l of falling) if (!l.gust) fresh++;
        if (fresh < maxFalling() && Math.random() < dt * 4) falling.push(newLeaf(false));
        pointer.vx *= Math.max(0, 1 - dt * 8); pointer.vy *= Math.max(0, 1 - dt * 8);
    }

    function paint(g, l, y) {
        g.save();
        g.translate(l.x, y);
        g.rotate(l.rot);
        g.drawImage(images[l.tint], -l.size / 2, -l.size / 2, l.size, l.size);
        g.restore();
    }

    // Drifting leaves pass behind the panels; blown ones are drawn in front so they can be seen.
    // The heap has its own canvas fixed to the end of the page, so it scrolls with the content.
    let frontBusy = false;
    function draw() {
        bg.clearRect(0, 0, W, H);
        let gusty = false;
        for (const l of falling) if (l.gust > 0) gusty = true; else paint(bg, l, l.y);
        if (gusty || frontBusy) {
            fg.clearRect(0, 0, W, H);
            for (const l of falling) if (l.gust > 0) paint(fg, l, l.y);
            frontBusy = gusty;
        }
        if (dirty) {
            pg.clearRect(0, 0, W, tall);
            for (const l of resting) paint(pg, l, tall - lift0() - l.up - l.size * .2);
            dirty = false;
        }
    }

    function frame(now) {
        const dt = Math.min(.05, (now - last) / 1000);
        last = now;
        ground = pile.getBoundingClientRect().bottom - lift0();   // where the page ends, in screen terms
        step(dt, now / 1000);
        draw();
        raf = requestAnimationFrame(frame);
    }

    function resize() {
        const dpr = Math.min(window.devicePixelRatio || 1, 2), old = W;
        W = document.documentElement.clientWidth; H = window.innerHeight;
        tall = maxHeap() + lift0() + 40;
        for (const [c, g, h] of [[back, bg, H], [front, fg, H], [pile, pg, tall]]) {
            c.width = W * dpr; c.height = h * dpr;
            c.style.width = W + 'px'; c.style.height = h + 'px';
            g.setTransform(dpr, 0, 0, dpr, 0, 0);
        }
        if (old !== W) {                                          // spread the heap over the new width
            const keep = resting;
            resting = []; heap = new Array(Math.ceil(W / COL)).fill(0);
            for (const l of keep) { if (old) l.x *= W / old; settle(l); }
        }
        dirty = true;
    }

    // The heap is kept while you move between pages in this tab. Reloading starts with none.
    function save() {
        try {
            sessionStorage.setItem(STORE, JSON.stringify(resting.map(l => [+(l.x / W).toFixed(4), +l.rot.toFixed(2), Math.round(l.size), l.tint])));
        } catch (e) { /* storage may be blocked */ }
    }
    function restore() {
        let saved = null;
        try {
            const nav = performance.getEntriesByType('navigation')[0];
            if (!nav || nav.type !== 'reload') saved = JSON.parse(sessionStorage.getItem(STORE));
        } catch (e) { /* ignore */ }
        if (!Array.isArray(saved)) return;
        for (const s of saved) {
            const l = newLeaf(false);
            l.x = s[0] * W; l.rot = s[1]; l.size = s[2]; l.tint = s[3] % TINTS.length;
            settle(l);
        }
    }

    function canvas(id, z, place) {
        const c = document.createElement('canvas');
        c.id = id;
        c.setAttribute('aria-hidden', 'true');
        c.style.cssText = (place || 'position:fixed;left:0;top:0') + ';pointer-events:none;z-index:' + z;
        document.body.appendChild(c);
        return c;
    }

    function move(e) {
        const now = performance.now(), dt = Math.max(16, now - pointer.at) / 1000;
        if (pointer.on) {
            pointer.vx = Math.max(-1500, Math.min(1500, (e.clientX - pointer.x) / dt));
            pointer.vy = Math.max(-1500, Math.min(1500, (e.clientY - pointer.y) / dt));
        }
        pointer.x = e.clientX; pointer.y = e.clientY; pointer.at = now; pointer.on = true;
    }
    const away = () => { pointer.on = false; };

    function run() {
        cancelAnimationFrame(raf);
        if (document.hidden || reduce.matches) return;
        last = performance.now();
        raf = requestAnimationFrame(frame);
    }

    function start() {
        if (back || reduce.matches) return;
        images = TINTS.map(leafImage);
        back = canvas('leaves', -1);
        front = canvas('leaf-gust', 20);                          // under pop-ups, over page content
        pile = canvas('leaf-heap', 20, 'position:absolute;left:0;bottom:0');
        bg = back.getContext('2d'); fg = front.getContext('2d'); pg = pile.getContext('2d');
        document.body.classList.add('leafy');
        resize();
        restore();
        falling = Array.from({ length: maxFalling() }, () => newLeaf(true));
        addEventListener('resize', resize);
        addEventListener('pointermove', move, { passive: true });
        addEventListener('pointerdown', move, { passive: true });
        addEventListener('pointerup', e => { if (e.pointerType !== 'mouse') away(); });
        addEventListener('pointercancel', away);
        document.documentElement.addEventListener('pointerleave', away);
        addEventListener('blur', away);
        addEventListener('pagehide', save);
        document.addEventListener('visibilitychange', run);
        run();
    }

    reduce.addEventListener('change', () => {
        if (!back) return start();
        back.hidden = front.hidden = pile.hidden = reduce.matches;
        run();
    });
    if (document.body) start(); else document.addEventListener('DOMContentLoaded', start);
})();
