(function () {
  const cfg = window.APP_CONFIG || {};

  // Populate dynamic metadata from config.js
  document.querySelectorAll("[data-app-version]").forEach((el) => {
    el.textContent = "v" + (cfg.version || "1.0");
  });
  document.querySelectorAll("[data-apk-size]").forEach((el) => {
    el.textContent = cfg.apkSize || "78 MB";
  });
  document.querySelectorAll("[data-credit]").forEach((el) => {
    el.textContent = cfg.creditName || "Nayeem Sheikh";
  });

  // Toast helper
  const toastEl = document.getElementById("toast");
  let toastTimer = null;
  function showToast(message) {
    if (!toastEl) return;
    toastEl.textContent = message;
    toastEl.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove("show"), 4200);
  }

  // APK Download Button Handler
  const setupModal = document.getElementById("setupModal");
  const closeSetupBtn = document.getElementById("closeSetupModal");

  async function handleDownload(e) {
    e.preventDefault();
    const url = (cfg.apkUrl || "").trim();
    if (!url) {
      setupModal?.classList.add("open");
      return;
    }

    // If relative path, verify file exists before triggering download so user doesn't hit 404
    const isExternal = /^https?:\/\//i.test(url);
    if (!isExternal) {
      try {
        const res = await fetch(url, { method: "HEAD" });
        if (!res.ok) {
          setupModal?.classList.add("open");
          return;
        }
      } catch (_) {
        setupModal?.classList.add("open");
        return;
      }
    }

    showToast("APK ডাউনলোড শুরু হচ্ছে... অনুগ্রহ করে অপেক্ষা করুন।");
    const link = document.createElement("a");
    link.href = url;
    link.download = cfg.apkFileName || "SIP-Dialer-v1.0.apk";
    if (isExternal) {
      link.target = "_blank";
      link.rel = "noopener noreferrer";
    }
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  }

  document.querySelectorAll("[data-download-apk]").forEach((btn) => {
    btn.addEventListener("click", handleDownload);
  });

  closeSetupBtn?.addEventListener("click", () => setupModal?.classList.remove("open"));
  setupModal?.addEventListener("click", (e) => {
    if (e.target === setupModal) setupModal.classList.remove("open");
  });

  // Screenshot Filter Tabs
  const tabBtns = Array.from(document.querySelectorAll("[data-screen-filter]"));
  const screenCards = Array.from(document.querySelectorAll(".screen-card"));

  tabBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const filter = btn.getAttribute("data-screen-filter");
      tabBtns.forEach((b) => b.classList.toggle("active", b === btn));
      screenCards.forEach((card) => {
        const cat = card.getAttribute("data-category");
        const visible = filter === "all" || cat === filter;
        card.classList.toggle("hidden", !visible);
      });
    });
  });

  // Screenshot Lightbox Viewer
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightboxImg");
  const lightboxTitle = document.getElementById("lightboxTitle");
  const lightboxDesc = document.getElementById("lightboxDesc");
  const lightboxCounter = document.getElementById("lightboxCounter");
  const closeLightboxBtn = document.getElementById("closeLightbox");
  const prevScreenBtn = document.getElementById("prevScreen");
  const nextScreenBtn = document.getElementById("nextScreen");

  const galleryItems = screenCards.map((card) => ({
    src: card.querySelector("img")?.getAttribute("src") || "",
    title: card.querySelector("h3")?.textContent || "",
    desc: card.querySelector("p")?.textContent || "",
  }));

  let currentIdx = 0;

  function renderLightbox(index) {
    if (!galleryItems.length) return;
    currentIdx = (index + galleryItems.length) % galleryItems.length;
    const item = galleryItems[currentIdx];
    if (lightboxImg) lightboxImg.src = item.src;
    if (lightboxImg) lightboxImg.alt = item.title;
    if (lightboxTitle) lightboxTitle.textContent = item.title;
    if (lightboxDesc) lightboxDesc.textContent = item.desc;
    if (lightboxCounter) {
      lightboxCounter.textContent = `${currentIdx + 1} / ${galleryItems.length}`;
    }
  }

  screenCards.forEach((card, idx) => {
    card.addEventListener("click", () => {
      renderLightbox(idx);
      lightbox?.classList.add("open");
    });
  });

  closeLightboxBtn?.addEventListener("click", () => lightbox?.classList.remove("open"));
  prevScreenBtn?.addEventListener("click", () => renderLightbox(currentIdx - 1));
  nextScreenBtn?.addEventListener("click", () => renderLightbox(currentIdx + 1));

  lightbox?.addEventListener("click", (e) => {
    if (e.target === lightbox) lightbox.classList.remove("open");
  });

  document.addEventListener("keydown", (e) => {
    if (!lightbox?.classList.contains("open")) return;
    if (e.key === "Escape") lightbox.classList.remove("open");
    if (e.key === "ArrowLeft") renderLightbox(currentIdx - 1);
    if (e.key === "ArrowRight") renderLightbox(currentIdx + 1);
  });

  // FAQ Accordion
  document.querySelectorAll(".faq-q").forEach((btn) => {
    btn.addEventListener("click", () => {
      const item = btn.closest(".faq-item");
      const wasOpen = item?.classList.contains("open");
      document.querySelectorAll(".faq-item").forEach((el) => el.classList.remove("open"));
      if (!wasOpen) item?.classList.add("open");
    });
  });
})();
