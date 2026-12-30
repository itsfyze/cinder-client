package dev.cinder.dropdown.client.ui;

import dev.cinder.dropdown.client.AnimationPreferences;
import dev.cinder.dropdown.client.ArgbColors;
import dev.cinder.dropdown.client.ColorPalette;
import dev.cinder.dropdown.client.Easing;
import dev.cinder.dropdown.client.TweenValue;
import dev.cinder.dropdown.client.module.DropdownRegistry;
import dev.cinder.dropdown.client.module.Module;
import dev.cinder.dropdown.client.module.ModuleCategory;
import dev.cinder.dropdown.client.render.FontManager;
import dev.cinder.dropdown.client.render.IconCache;
import dev.cinder.dropdown.client.setting.BooleanSetting;
import dev.cinder.dropdown.client.setting.ChoiceSetting;
import dev.cinder.dropdown.client.setting.ColorSetting;
import dev.cinder.dropdown.client.setting.KeybindSetting;
import dev.cinder.dropdown.client.setting.NumberSetting;
import dev.cinder.dropdown.client.setting.Setting;
import dev.cinder.dropdown.client.setting.StringSetting;
import dev.cinder.fabric.ui.CinderTheme;
import dev.cinder.fabric.update.CinderUpdates;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class DropdownPanelMenu {
   private static final float PANEL_WIDTH = 210.0F;
   private static final float PANEL_GAP = 12.0F;
   private static final float HEADER_HEIGHT = 38.0F;
   private static final float MODULE_ROW_HEIGHT = 30.0F;
   private static final float FOOTER_HEIGHT = 44.0F;
   private static final float FOOTER_BUTTON_HEIGHT = 26.0F;
   private static final float FOOTER_BUTTON_WIDTH = 118.0F;
   private static final float FOOTER_GAP = 10.0F;
   private static final List<dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup> PANEL_GROUPS = Arrays.stream(ModuleCategory.values())
      .map(category -> new dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup(category.getDisplayName(), category.getIconId(), List.of(category)))
      .toList();
   private static final dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup FAVORITES_GROUP = new dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup(
      "Favorites", "star", List.of()
   );
   private final List<dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup> groups;
   private final List<dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel> panels = new ArrayList<>();
   private final Map<Setting<?>, String> groupLabels = new IdentityHashMap<>();
   private int columns;
   private float lastScale;
   private String filter = "";
   private dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel sliderPanel;
   private String draft = "";
   private boolean rejected;
   private final Map<Module, TweenValue> moduleAnimations = new IdentityHashMap<>();
   private final TweenValue visibility = new TweenValue(220.0F, 0.0F, Easing.OUT_QUART);
   private boolean closing;
   private String query = "";
   private String searchLabel;
   private int previousMatches = -1;
   private String resultLabel = "";
   private String hoverText;
   private String lastHover;
   private long hoverStarted;
   private static final long TOOLTIP_DELAY_NANOS = 350000000L;
   private static final float TOOLTIP_LINE_HEIGHT = 15.0F;
   private static final String[] FOOTER_LABELS = new String[]{"HUD editor", "Configs", "Theme Color", "Updates"};
   private static final String[] FOOTER_TOOLTIPS = new String[]{
      "Open the HUD editor.", "Manage and share configurations.", "Pick the client theme color.", "Check for Cinder updates and read the changelog."
   };
   private final Runnable[] footerActions = new Runnable[4];
   private static final String[] CHANNEL_NAMES = new String[]{"Red", "Green", "Blue"};
   private dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel dragged;
   private float dragOffsetX;
   private float dragOffsetY;
   private Module keyCapture;
   private StringSetting textCapture;
   private ColorSetting colorEditor;
   private float colorEditorX;
   private float colorEditorY;
   private int colorChannel = -1;
   private boolean updatesOpen;
   private float updatesScroll;
   private String updatesLinesKey = "";
   private List<String> updatesLines = List.of();
   private float updatesTextHeight;
   /** Config Manager overlay state; a ConfigsSource is supplied by the client, null hides the modal. */
   private ConfigsSource configsSource;
   private boolean configsOpen;
   private float configsScroll;
   private boolean configsRecent = true;
   private boolean configsImportMode;
   private int configsField; // 0 = none, 1 = search, 2 = name, 3 = import code
   private String configsSearch = "";
   private String configsName = "";
   private String configsImport = "";
   private String configsSelected;
   private String configsMessage = "";
   private boolean configsError;
   private String configsDanger; // armed "delete" | "reset" two-step confirm, null otherwise
   private long configsDangerAt;
   private List<ConfigsSource.Profile> configsItems = List.of();
   private List<ConfigsSource.Profile> configsSorted = List.of();
   private String configsActiveName = "";
   private NumberSetting draggedNumber;
   private float lastWidth = -1.0F;
   private float lastHeight = -1.0F;
   private float menuScale = 0.75F;
   private final Map<Module, String> searchIndex = new IdentityHashMap<>();
   private final Map<Panel, Set<Module>> autoExpanded = new HashMap<>();
   private static final int UPDATES_BUTTONS = 3;

   DropdownPanelMenu() {
      List<dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup> layout = new ArrayList<>();
      layout.add(FAVORITES_GROUP);

      for (dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup group : PANEL_GROUPS) {
         if (group.categories().stream().anyMatch(category -> !DropdownRegistry.getModules(category).isEmpty())) {
            layout.add(group);
         }
      }

      this.groups = List.copyOf(layout);
      this.columns = Math.max(1, this.groups.size());
      this.footerActions[3] = () -> {
         this.updatesOpen = true;
         this.updatesScroll = 0.0F;
         CinderUpdates.markWhatsNewSeen();
      };
   }

   void fitColumns(float width, float pixelRatio) {
      int capacity = Math.max(1, (int)(((width - 24.0F) * pixelRatio / 0.75F + 12.0F) / 222.0F));
      int rows = Math.max(1, Math.ceilDiv(this.groups.size(), capacity));
      int next = Math.max(1, Math.ceilDiv(this.groups.size(), rows));
      if (this.columns != next) {
         this.columns = next;
         this.lastWidth = -1.0F;
      }
   }

   float scaleForWidth(float width) {
      float designWidth = this.columns * 222.0F - 12.0F;
      return Math.min(0.75F, Math.max(1.0F, width - 24.0F) / designWidth);
   }

   void render(FontManager font, float mouseX, float mouseY, float width, float height, float scale) {
      this.menuScale = scale;
      this.visibility.animateTo(this.closing ? 0.0F : 1.0F);
      if (!AnimationPreferences.isEnabled()) {
         this.visibility.snapTo(this.visibility.getTarget());
      }

      this.ensurePanels(width, height);
      ColorPalette.apply(CinderTheme.rgb());
      font.update2();
      font.apply3(this.visibility.getValue());
      this.hoverText = null;
      int matches = 0;

      for (dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel : this.panels) {
         List<Module> modules = this.visibleModules(panel);
         matches += modules.size();
         this.renderPanel(font, panel, modules, mouseX, mouseY, height);
      }

      if (matches != this.previousMatches) {
         this.resultLabel = matches + (matches == 1 ? " result" : " results");
         this.previousMatches = matches;
      }

      this.renderSearch(font, mouseX, mouseY, width, height);
      this.renderFooter(font, mouseX, mouseY, width, height);
      if (this.hoverText != null
         && this.colorEditor == null
         && !this.updatesOpen
         && !this.configsOpen
         && this.dragged == null
         && this.draggedNumber == null
         && this.textCapture == null
         && this.keyCapture == null) {
         long now = System.nanoTime();
         if (!this.hoverText.equals(this.lastHover)) {
            this.lastHover = this.hoverText;
            this.hoverStarted = now;
         }

         if (now - this.hoverStarted >= 350000000L) {
            this.renderTooltip(font, mouseX, mouseY, width, height);
         }
      } else {
         this.lastHover = null;
      }

      if (this.colorEditor != null) {
         this.renderColorEditor(font, mouseX, mouseY, width, height);
      }

      if (this.updatesOpen) {
         this.renderUpdates(font, mouseX, mouseY, width, height);
      }

      if (this.configsOpen) {
         this.renderConfigs(font, mouseX, mouseY, width, height);
      }

      font.update3();
   }

   private List<String> wrapLines(FontManager font, String text, float maxWidth, float size) {
      List<String> lines = new ArrayList<>();
      if (text != null && !text.isBlank()) {
         for (String paragraph : text.split("\n", -1)) {
            String line = "";

            for (String word : paragraph.strip().split(" ")) {
               if (!word.isEmpty()) {
                  if (line.isEmpty()) {
                     line = word;
                  } else {
                     String candidate = line + " " + word;
                     if (font.computeFloat(candidate, size) > maxWidth) {
                        lines.add(line);
                        line = word;
                     } else {
                        line = candidate;
                     }
                  }
               }
            }

            if (!line.isBlank()) {
               lines.add(line);
            }
         }

         return lines;
      } else {
         return lines;
      }
   }

   private void renderTooltip(FontManager font, float mouseX, float mouseY, float width, float height) {
      ColorPalette palette = ColorPalette.getInstance();
      float usable = Math.max(1.0F, (width - 16.0F) / this.menuScale - 60.0F);
      List<String> lines = this.wrapLines(font, this.hoverText, usable, 12.5F);
      if (!lines.isEmpty()) {
         boolean titled = lines.size() > 1;
         float w = 22.0F;

         for (int i = 0; i < lines.size(); i++) {
            float size = titled && i == 0 ? 13.0F : 12.0F;
            w = Math.max(w, Math.min(usable, font.computeFloat(lines.get(i), size)) + 22.0F);
         }

         w = Math.min(w, Math.max(1.0F, (width - 16.0F) / this.menuScale - 0.1F));
         float h = lines.size() * 15.0F + 10.0F;
         float left = Math.max(this.menuCoordinate(8.0F, width), Math.min(mouseX + 10.0F, this.menuCoordinate(width - 8.0F, width) - w));
         float bottomLimit = this.menuCoordinate(height - 44.0F, height);
         float top = mouseY + 38.0F > bottomLimit ? mouseY - h - 6.0F : mouseY + 12.0F;
         if (top + h > bottomLimit) {
            top = Math.max(this.menuCoordinate(8.0F, height), bottomLimit - h);
         }

         font.render(left, top, w, h, 5.0F, -15263717);
         font.render(left, top, w, h, 5.0F, 1.0F, CinderTheme.readable());

         for (int i = 0; i < lines.size(); i++) {
            float size = titled && i == 0 ? 13.0F : 12.0F;
            int color = titled && i == 0 ? -986894 : palette.computeInt17();
            font.computeFloat(lines.get(i), left + 10.0F, top + 8.0F + i * 15.0F + 7.5F, size, color, w - 20.0F);
         }
      }
   }

   void beginClose() {
      this.closing = true;
      this.visibility.animateTo(0.0F);
   }

   boolean isClosed() {
      return this.closing && this.visibility.getValue() < 0.01F;
   }

   float opacity() {
      return this.visibility.getValue();
   }

   void setFooterAction(int index, Runnable action) {
      this.footerActions[index] = action;
   }

   private int footerButtons() {
      int count = 0;

      for (Runnable action : this.footerActions) {
         if (action != null) {
            count++;
         }
      }

      return count;
   }

   private float footerButtonWidth(float width) {
      int count = Math.max(1, this.footerButtons());
      return Math.min(118.0F, (width / this.menuScale - 24.0F - (count - 1) * 10.0F) / count);
   }

   private void ensurePanels(float width, float height) {
      if (this.panels.isEmpty() || width != this.lastWidth || height != this.lastHeight || this.menuScale != this.lastScale) {
         this.lastWidth = width;
         this.lastHeight = height;
         this.lastScale = this.menuScale;
         this.release();
         this.panels.clear();
         int rows = Math.max(1, Math.ceilDiv(this.groups.size(), this.columns));
         float top = this.menuCoordinate(8.0F, height) + 54.0F;
         float bottom = this.menuCoordinate(height - 44.0F, height);
         float stride = (bottom - top + 12.0F) / rows;

         for (int i = 0; i < this.groups.size(); i++) {
            int row = i / this.columns;
            int rowCount = Math.min(this.columns, this.groups.size() - row * this.columns);
            float rowWidth = rowCount * 222.0F - 12.0F;
            float x = (width - rowWidth) / 2.0F + i % this.columns * 222.0F;
            this.panels.add(new dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel(this.groups.get(i), x, top + row * stride, stride - 12.0F));
         }
      }
   }

   private float menuCoordinate(float screenCoordinate, float extent) {
      return extent / 2.0F + (screenCoordinate - extent / 2.0F) / this.menuScale;
   }

   private String haystack(Module module) {
      return this.searchIndex.computeIfAbsent(module, m -> {
         StringBuilder text = new StringBuilder(m.getName().toLowerCase(Locale.ROOT)).append('\n');
         String description = m.getDescription();
         if (description != null && !description.isBlank()) {
            text.append(description.toLowerCase(Locale.ROOT)).append('\n');
         }

         for (Setting<?> setting : m.getSettings()) {
            text.append(setting.getName().toLowerCase(Locale.ROOT)).append('\n');
            String settingDescription = setting.getDescription();
            if (settingDescription != null && !settingDescription.isBlank()) {
               text.append(settingDescription.toLowerCase(Locale.ROOT)).append('\n');
            }
         }

         return text.toString();
      });
   }

   private List<Module> applyFilter(List<Module> source, dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel) {
      if (this.filter.isEmpty()) {
         return source;
      }

      List<Module> primary = new ArrayList<>();
      List<Module> secondary = new ArrayList<>();

      for (Module module : source) {
         if (module.getName().toLowerCase(Locale.ROOT).contains(this.filter)) {
            primary.add(module);
         } else if (this.haystack(module).contains(this.filter)) {
            secondary.add(module);
            if (panel != null && panel.expandedModules.add(module)) {
               this.autoExpanded.computeIfAbsent(panel, key -> new HashSet<>()).add(module);
            }
         }
      }

      List<Module> matched = new ArrayList<>(primary);
      matched.addAll(secondary);
      return List.copyOf(matched);
   }

   private void clearAutoExpand() {
      if (!this.autoExpanded.isEmpty()) {
         // Only collapse (panel, module) pairs this search auto-expanded: a module manually
         // expanded in another panel — e.g. its category — must stay expanded.
         for (Map.Entry<Panel, Set<Module>> expanded : this.autoExpanded.entrySet()) {
            expanded.getKey().expandedModules.removeAll(expanded.getValue());
         }

         this.autoExpanded.clear();
      }
   }

   private List<Module> visibleModules(dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel) {
      if (panel.favorites) {
         panel.filtered = this.applyFilter(DropdownRegistry.favoriteModules(), panel);
         return panel.filtered;
      }

      if (!this.filter.equals(panel.previousFilter)) {
         panel.previousFilter = this.filter;
         panel.scroll = 0.0F;
         panel.filtered = this.applyFilter(panel.modules, panel);
      }

      return panel.filtered;
   }

   private void search(String text) {
      this.query = text;
      this.searchLabel = null;
      this.filter = this.query.toLowerCase(Locale.ROOT).strip();
      // Clear auto-expansions once per query change: panels refresh lazily, and clearing per
      // panel would let a later panel's refresh collapse an earlier panel's same-query matches.
      this.clearAutoExpand();
   }

   private void renderPanel(
      FontManager font, dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel, List<Module> modules, float mouseX, float mouseY, float height
   ) {
      ColorPalette palette = ColorPalette.getInstance();
      float contentHeight = panel.contentHeight(modules);
      panel.fold.animateTo(panel.collapsed ? 0.0F : 1.0F);
      float bodyHeight = Math.min(contentHeight, panel.maxBodyHeight(height, this.menuScale)) * panel.fold.getValue();
      float totalHeight = 38.0F + bodyHeight;
      boolean hovered = this.hit(mouseX, mouseY, panel.x, panel.y, 210.0F, totalHeight);
      if (hovered) {
         this.hoverText = null;
      }

      panel.hover.animateTo(hovered ? 1.0F : 0.0F);
      font.update2();
      font.render2(panel.x, panel.y, 210.0F, 38.0F + bodyHeight, 9.0F, 10.0F, ArgbColors.withOpacity(-16777216, 0.32F));
      if (bodyHeight > 0.5F) {
         font.render(panel.x, panel.y + 38.0F, 210.0F, bodyHeight, 0.0F, 0.0F, 9.0F, 9.0F, palette.computeInt7(), palette.computeInt8());
      }

      float corner = Math.max(0.0F, 9.0F - bodyHeight);
      int accent = CinderTheme.readable();
      float hot = panel.hover.getValue();
      font.render(
         panel.x,
         panel.y,
         210.0F,
         38.0F,
         9.0F,
         9.0F,
         corner,
         corner,
         ArgbColors.lerp(palette.computeInt5(), CinderTheme.selection(), 0.18F * hot),
         palette.computeInt6()
      );
      if (bodyHeight > 0.5F) {
         float lineY = panel.y + 38.0F - 1.5F;
         font.render(panel.x, lineY, 210.0F, 1.5F, 0.0F, 684178654);
         font.render(panel.x + 8.0F, lineY, 24.0F + hot * 12.0F, 2.0F, 1.0F, -27305, -3372033, false);
      }

      int icon = IconCache.get(panel.iconId);
      if (icon > 0) {
         font.render(icon, panel.x + 10.0F, panel.y + 9.0F, 20.0F, 20.0F, accent);
      }

      float titleX = panel.x + (icon > 0 ? 36 : 12);
      font.computeFloat(panel.title, titleX, panel.y + 19.0F, 16.5F, palette.computeInt16(), panel.x + 210.0F - titleX - 53.0F);
      if (panel.lastCount != modules.size()) {
         panel.countLabel = Integer.toString(modules.size());
         panel.lastCount = modules.size();
      }

      font.computeFloat3(
         panel.countLabel, panel.x + 210.0F - 32.0F, panel.y + 19.0F, 12.0F, !this.filter.isEmpty() && !modules.isEmpty() ? accent : palette.computeInt17()
      );
      font.update2();
      font.apply(panel.x + 210.0F - 16.0F, panel.y + 19.0F);
      font.apply2(panel.fold.getValue() * (float) (Math.PI / 2));
      font.render(0.0F, 0.0F, 4.5F, 1.8F, palette.computeInt18(), false);
      font.update3();
      if (bodyHeight <= 0.0F) {
         font.update3();
      } else {
         float clipTop = panel.y + 38.0F;
         float clipHeight = bodyHeight;
         if (mouseY < clipTop || mouseY > clipTop + clipHeight) {
            mouseY = Float.NEGATIVE_INFINITY;
         }

         float maxScroll = Math.max(0.0F, contentHeight - clipHeight);
         panel.scroll = Math.clamp(panel.scroll, 0.0F, maxScroll);
         font.update2();
         font.render(panel.x, clipTop, 210.0F, clipHeight);
         float rowY = clipTop + 6.0F - panel.scroll;

         for (Module module : modules) {
            float moduleHeight = 30.0F;
            if (rowY + moduleHeight >= clipTop && rowY <= clipTop + clipHeight) {
               this.renderModule(font, panel, module, panel.x + 6.0F, rowY, 198.0F, mouseX, mouseY);
            }

            rowY += moduleHeight + 3.0F;
            if (panel.expandedModules.contains(module)) {
               float drawer = this.drawerHeight(module);
               if (rowY + drawer >= clipTop && rowY <= clipTop + clipHeight) {
                  this.renderDrawer(font, panel, module, panel.x + 6.0F, rowY, 198.0F, mouseX, mouseY, drawer, clipTop, clipTop + clipHeight);
               }

               rowY += drawer;
            }

            rowY += 3.0F;
         }

         if (modules.isEmpty()) {
            String empty = panel.favorites && this.filter.isEmpty() ? "No favorites yet" : "No matches";
            font.computeFloat(empty, panel.x + 105.0F, clipTop + 16.0F, 12.0F, palette.computeInt17(), 186.0F, 2);
         }

         if (maxScroll > 0.5F) {
            float thumbHeight = Math.max(18.0F, clipHeight * clipHeight / contentHeight);
            float thumbY = clipTop + (clipHeight - thumbHeight) * panel.scroll / maxScroll;
            font.render(panel.x + 210.0F - 3.0F, thumbY, 1.5F, thumbHeight, 0.75F, palette.computeInt(0.45F));
         }

         font.update3();
         font.update3();
      }
   }

   private void renderModule(
      FontManager font, dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel, Module module, float x, float y, float w, float mouseX, float mouseY
   ) {
      ColorPalette palette = ColorPalette.getInstance();
      boolean on = module.isEnabled();
      boolean hover = this.hit(mouseX, mouseY, x, y, w, 30.0F);
      TweenValue state = this.moduleAnimations.computeIfAbsent(module, ignored -> new TweenValue(120.0F, on ? 1.0F : 0.0F, Easing.OUT_QUART));
      state.animateTo(on ? 1.0F : 0.0F);
      TweenValue hoverState = panel.rowHover.computeIfAbsent(module, ignored -> new TweenValue(90.0F, 0.0F, Easing.OUT_QUART));
      hoverState.animateTo(hover ? 1.0F : 0.0F);
      float enabled = state.getValue();
      float hot = hoverState.getValue();
      TweenValue expanded = panel.rowExpand.computeIfAbsent(module, ignored -> new TweenValue(160.0F, 0.0F, Easing.OUT_QUART));
      expanded.animateTo(panel.expandedModules.contains(module) ? 1.0F : 0.0F);
      float open = expanded.getValue();
      int accent = CinderTheme.readable();
      if (enabled > 0.0F || hot > 0.0F || open > 0.0F) {
         float fill = Math.max(enabled * 0.17F, open * 0.08F) + hot * 0.1F;
         font.render(x, y, w, 30.0F, 5.0F, ArgbColors.withOpacity(accent, fill));
         if (open > 0.0F) {
            font.render(x + 0.5F, y + 0.5F, w - 1.0F, 29.0F, 5.0F, 1.0F, ArgbColors.withOpacity(accent, 0.48F * open));
         }

         float mark = Math.max(enabled, hot * 0.6F);
         if (mark > 0.0F) {
            font.render(x + 3.0F, y + 15.0F - 8.0F * mark, 2.5F, 16.0F * mark, 1.0F, ArgbColors.withOpacity(accent, mark));
         }
      }

      String label = module.getName();
      String moduleDescription = module.getDescription();
      String bind = module.getKeybindSetting() == null ? "" : module.getKeybindSetting().getDisplayName();
      boolean bound = bind != null && !bind.isBlank() && !"None".equalsIgnoreCase(bind);
      float bindW = bound ? font.computeFloat(bind, 9.5F) + 6.0F : 0.0F;
      float rightReserve = 46.0F + (bound ? bindW : 0.0F);
      boolean hovering = hover && (moduleDescription == null || moduleDescription.isBlank()) && font.computeFloat(label, 14.5F) > w - rightReserve;
      if (hover && moduleDescription != null && !moduleDescription.isBlank()) {
         this.hoverText = label + (bound ? "  [" + bind + "]" : "") + "\n" + moduleDescription;
      } else if (hovering) {
         this.hoverText = label + (bound ? "  [" + bind + "]" : "");
      } else if (hover && bound) {
         this.hoverText = label + "  [" + bind + "]";
      }

      font.computeFloat(label, x + 10.0F + 2.0F * enabled, y + 15.0F, 14.5F, ArgbColors.lerp(palette.computeInt16(), accent, enabled * 0.85F), w - rightReserve);
      if (bound) {
         font.computeFloat(bind, x + w - 40.0F - bindW, y + 15.0F, 9.5F, palette.computeInt17(), bindW);
      }
      int star = IconCache.get("star");
      if (star > 0) {
         font.render(star, x + w - 34.0F, y + 8.0F, 14.0F, 14.0F, DropdownRegistry.isFavorite(module) ? -14006 : 1358954495);
      }

      font.update2();
      font.apply(x + w - 11.0F, y + 15.0F);
      font.apply2(open * (float) Math.PI / 2.0F);
      font.render(0.0F, 0.0F, 5.0F, 1.4F, ArgbColors.lerp(palette.computeInt18(), accent, Math.max(open, hot)), false);
      font.update3();
   }

   private void renderToggle(FontManager font, float cx, float cy, float value, ColorPalette palette) {
      float v = Math.clamp(value, 0.0F, 1.0F);
      font.render(cx - 10.0F, cy - 5.0F, 20.0F, 10.0F, 5.0F, ArgbColors.lerp(-10201234, palette.computeInt(), v));
      font.render2(cx - 5.0F + 10.0F * v, cy, 4.0F, ArgbColors.lerp(-527880, -1, v));
   }

   private void renderDrawer(
      FontManager font,
      dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel,
      Module module,
      float x,
      float y,
      float w,
      float mouseX,
      float mouseY,
      float h,
      float clipTop,
      float clipBottom
   ) {
      ColorPalette palette = ColorPalette.getInstance();
      font.render(x, y, w, h, 7.0F, palette.computeInt4());
      font.render(x + 0.5F, y + 0.5F, w - 1.0F, h - 1.0F, 7.5F, 1.0F, palette.computeInt14());
      font.computeFloat("Keybind", x + 12.0F, y + 20.0F, 12.5F, palette.computeInt16());
      KeybindSetting bind = module.getKeybindSetting();
      String keyText = this.keyCapture == module ? "Press key…" : bind.getDisplayName();
      boolean resetHover = this.hit(mouseX, mouseY, x + w - 118.0F, y + 9.0F, 42.0F, 22.0F);
      font.render(x + w - 118.0F, y + 9.0F, 42.0F, 22.0F, 5.0F, palette.computeInt10());
      font.render(x + w - 117.5F, y + 9.5F, 41.0F, 21.0F, 5.0F, 1.0F, resetHover ? CinderTheme.readable() : 0xFF575169);
      font.computeFloat("Reset", x + w - 97.0F, y + 20.0F, 10.5F, resetHover ? palette.computeInt16() : palette.computeInt17(), 36.0F, 2);
      if (resetHover) this.hoverText = "Reset this module's settings and keybind to defaults.";
      font.render(x + w - 70.0F, y + 7.0F, 58.0F, 26.0F, 5.0F, this.keyCapture == module ? palette.computeInt(0.12F) : palette.computeInt10());
      font.computeFloat(keyText, x + w - 64.0F, y + 20.0F, 11.0F, this.keyCapture == module ? palette.computeInt() : palette.computeInt16(), 48.0F);
      if (this.hit(mouseX, mouseY, x + w - 70.0F, y + 7.0F, 58.0F, 26.0F) && !bind.getDescription().isBlank()) {
         this.hoverText = "Keybind\n" + bind.getDescription();
      }

      float rowY = y + 39.0F;
      String group = null;

      for (Setting<?> setting : module.getSettings()) {
         if (setting.isVisible() && setting != bind) {
            String nextGroup = this.groupFor(setting);
            if (!nextGroup.equals(group)) {
               group = nextGroup;
               if (rowY + 21.0F >= clipTop && rowY <= clipBottom) {
                  font.computeFloat(group, x + 12.0F, rowY + 10.0F, 11.5F, CinderTheme.readable(), w - 24.0F);
                  float start = 22.0F + font.computeFloat(group, 11.5F);
                  if (start < w - 12.0F) {
                     font.render(x + start, rowY + 10.0F, w - start - 12.0F, 1.0F, 0.0F, palette.computeInt14());
                  }
               }

               rowY += 21.0F;
            }

            if (rowY > clipBottom) {
               break;
            }

            if (rowY + this.settingHeight(setting) >= clipTop) {
               this.renderSetting(font, panel, setting, x + 6.0F, rowY, w - 12.0F, mouseX, mouseY);
            }

            rowY += this.settingHeight(setting) + 5.0F;
         }
      }
   }

   private void renderSetting(
      FontManager font, dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel, Setting<?> setting, float x, float y, float w, float mouseX, float mouseY
   ) {
      ColorPalette palette = ColorPalette.getInstance();
      float h = this.settingHeight(setting);
      boolean hover = this.hit(mouseX, mouseY, x, y, w, h);
      font.render(x, y, w, h, 6.0F, ArgbColors.lerp(palette.computeInt10(), palette.computeInt11(), hover ? 0.45F : 0.0F));
      font.render(x + 0.5F, y + 0.5F, w - 1.0F, h - 1.0F, 5.5F, 1.0F, ArgbColors.lerp(palette.computeInt14(), palette.computeInt15(), hover ? 0.8F : 0.25F));
      boolean isText = setting instanceof StringSetting || setting instanceof ChoiceSetting;
      float labelSpace = isText ? w - 100.0F : (setting instanceof NumberSetting ? w * 0.55F : w - 54.0F);
      String settingDescription = setting.getDescription();
      if (hover && settingDescription != null && !settingDescription.isBlank()) {
         this.hoverText = setting.getName() + "\n" + settingDescription;
      } else if (hover && font.computeFloat(setting.getName(), 12.5F) > labelSpace) {
         this.hoverText = setting.getName();
      }

      font.computeFloat(setting.getName(), x + 7.0F, y + 16.0F, 12.5F, palette.computeInt16(), labelSpace);
      if (setting instanceof NumberSetting) {
         font.computeFloat(this.settingValue(setting), x + w - 7.0F, y + 16.0F, 11.5F, CinderTheme.readable(), w * 0.35F, 4);
         NumberSetting number = (NumberSetting)setting;
         float barX = x + 9.0F;
         float barY = y + 34.0F;
         float barW = w - 18.0F;
         float fraction = (float)Math.clamp(number.getFraction(), 0.0, 1.0);
         font.render(barX, barY, barW, 4.0F, 2.0F, 1358954495);
         if (fraction > 0.0F) {
            font.render(barX, barY, barW * fraction, 4.0F, 2.0F, CinderTheme.readable());
         }

         float thumbX = barX + barW * fraction;
         font.render2(thumbX, barY + 2.0F, 4.5F, palette.computeInt16());
      } else if (setting instanceof BooleanSetting bool) {
         this.renderToggle(font, x + w - 16.0F, y + 16.0F, bool.getValue() ? 1.0F : 0.0F, palette);
      } else if (setting instanceof ColorSetting color) {
         font.render(x + w - 38.0F, y + 6.0F, 30.0F, 20.0F, 5.0F, color.getValue() | 0xFF000000);
         font.render(x + w - 38.0F, y + 6.0F, 30.0F, 20.0F, 5.0F, 1.0F, palette.computeInt17());
      } else {
         boolean capture = setting == this.textCapture;
         font.render(x + w - 86.0F, y + 4.0F, 78.0F, 24.0F, 5.0F, capture ? palette.computeInt(0.14F) : palette.computeInt6());
         String value = capture ? this.draft : this.settingValue(setting);
         if (capture) {
            int start = Math.max(0, value.length() - 9);
            if (start < value.length() && Character.isLowSurrogate(value.charAt(start))) {
               start++;
            }

            value = this.rejected ? "Invalid" : value.substring(start) + "|";
         }

         if (hover && !capture && value.length() <= 128 && font.computeFloat(value, 11.0F) > 66.0F) {
            this.hoverText = value;
         }

         font.computeFloat(
            value, x + w - 80.0F, y + 16.0F, 11.0F, capture && this.rejected ? -30584 : (capture ? CinderTheme.readable() : palette.computeInt16()), 66.0F
         );
      }
   }

   private float drawerHeight(Module module) {
      float height = 39.0F;
      String group = null;

      for (Setting<?> setting : module.getSettings()) {
         if (setting.isVisible() && setting != module.getKeybindSetting()) {
            String next = this.groupFor(setting);
            if (!next.equals(group)) {
               group = next;
               height += 21.0F;
            }

            height += this.settingHeight(setting) + 5.0F;
         }
      }

      return Math.max(52.0F, height + 6.0F);
   }

   private float settingHeight(Setting<?> setting) {
      return setting instanceof NumberSetting ? 44.0F : 32.0F;
   }

   private String groupFor(Setting<?> setting) {
      return this.groupLabels.computeIfAbsent(setting, dev.cinder.dropdown.client.ui.DropdownPanelMenu::classify);
   }

   private static String classify(Setting<?> setting) {
      if (setting instanceof KeybindSetting) {
         return "Advanced";
      } else {
         return !(setting instanceof ColorSetting)
               && !setting.getName().toLowerCase(Locale.ROOT).matches(".*(color|colour|opacity|alpha|render|outline|tracer|glow|fill|width|scale|fade).*")
            ? "General"
            : "Visuals";
      }
   }

   private String settingValue(Setting<?> setting) {
      if (setting instanceof BooleanSetting value) {
         return value.getValue() ? "On" : "Off";
      } else if (setting instanceof NumberSetting value) {
         return value.getFormattedValue();
      } else if (setting instanceof ChoiceSetting value) {
         return String.valueOf(value.getValue());
      } else if (setting instanceof ColorSetting value) {
         return value.getString();
      } else if (setting instanceof KeybindSetting value) {
         return value.getDisplayName();
      } else if (setting instanceof StringSetting value) {
         return ((String)value.getValue()).isBlank() ? "Enter value" : (String)value.getValue();
      } else {
         return String.valueOf(setting.getValue());
      }
   }

   private void renderSearch(FontManager font, float mouseX, float mouseY, float width, float height) {
      ColorPalette palette = ColorPalette.getInstance();
      float x = (width - 280.0F) / 2.0F;
      float y = this.menuCoordinate(8.0F, height);
      boolean hover = this.hit(mouseX, mouseY, x, y, 280.0F, 32.0F);
      boolean active = !this.query.isEmpty();
      int accent = CinderTheme.readable();
      font.render2(x, y, 280.0F, 32.0F, 8.0F, 6.0F, 1157627904);
      font.render(x, y, 280.0F, 32.0F, 8.0F, palette.computeInt5());
      font.render(x + 0.5F, y + 0.5F, 279.0F, 31.0F, 8.0F, 1.0F, !hover && !active ? -11054743 : accent);
      int mark = IconCache.get("cinder");
      if (mark > 0) {
         font.render(mark, x + 4.0F, y + 3.0F, 26.0F, 26.0F, -27305);
      }

      if (this.searchLabel == null) {
         String text = this.query + "|";

         while (text.length() > 1 && font.computeFloat(text, 13.5F) > 130.0F) {
            text = text.substring(text.offsetByCodePoints(0, 1));
         }

         this.searchLabel = text;
      }

      font.computeFloat(active ? this.searchLabel : "Search modules", x + 33.0F, y + 16.0F, 13.5F, palette.computeInt16());
      if (active) {
         font.computeFloat(this.resultLabel, x + 244.0F, y + 16.0F, 11.5F, this.previousMatches == 0 ? -27305 : accent, 75.0F, 4);
         font.render5(x + 256.0F, y + 11.0F, 10.0F, 1.5F, palette.computeInt17());
      }
   }

   private void renderFooter(FontManager font, float mouseX, float mouseY, float width, float height) {
      if (this.footerButtons() != 0) {
         ColorPalette palette = ColorPalette.getInstance();
         float w = this.footerButtonWidth(width);
         float h = 26.0F;
         float total = this.footerButtons() * w + (this.footerButtons() - 1) * 10.0F;
         float x = (width - total) / 2.0F;
         float y = this.menuCoordinate(height - 44.0F + 10.0F, height);

         for (int i = 0; i < this.footerActions.length; i++) {
            if (this.footerActions[i] != null) {
               boolean hover = this.hit(mouseX, mouseY, x, y, w, h);
               font.render2(x, y, w, h, 8.0F, 6.0F, 1157627904);
               font.render(x, y, w, h, 8.0F, palette.computeInt5());
               font.render(x + 0.5F, y + 0.5F, w - 1.0F, h - 1.0F, 8.0F, 1.0F, hover ? CinderTheme.readable() : -11054743);
               String label = this.footerLabel(i);
               String tip = this.footerTooltip(i);
               if (hover) {
                  this.hoverText = tip;
               }
               font.computeFloat(label, x + w / 2.0F, y + h / 2.0F, 13.5F, palette.computeInt16(), w - 12.0F, 2);
               if (i == 3 && (CinderUpdates.needsWhatsNew() || CinderUpdates.updateAvailable())) {
                  font.render(x + w - 10.0F, y + 6.0F, 5.0F, 5.0F, 2.5F, CinderUpdates.updateAvailable() ? -27305 : CinderTheme.readable());
               }
               x += w + 10.0F;
            }
         }
      }
   }

   private void renderColorEditor(FontManager font, float mouseX, float mouseY, float width, float height) {
      ColorPalette palette = ColorPalette.getInstance();
      float w = Math.min(300.0F, width - 32.0F);
      float h = 156.0F;
      this.colorEditorX = (width - w) / 2.0F;
      this.colorEditorY = (height - h) / 2.0F;
      font.render(this.menuCoordinate(0.0F, width), this.menuCoordinate(0.0F, height), width / this.menuScale, height / this.menuScale, 0.0F, -1526266614);
      font.render(this.colorEditorX, this.colorEditorY, w, h, 12.0F, palette.computeInt3(), palette.computeInt4(), true);
      font.computeFloat(this.colorEditor.getName(), this.colorEditorX + 14.0F, this.colorEditorY + 22.0F, 14.0F, palette.computeInt16(), w - 50.0F);
      font.render(this.colorEditorX + w - 32.0F, this.colorEditorY + 8.0F, 20.0F, 20.0F, 5.0F, this.colorEditor.getValue() | 0xFF000000);
      font.render(this.colorEditorX + 14.0F, this.colorEditorY + 35.0F, w - 28.0F, 1.0F, 0.0F, palette.computeInt14());

      for (int i = 0; i < 3; i++) {
         float y = this.colorEditorY + 46.0F + i * 28.0F;
         int channel = this.colorChannel(this.colorEditor.getValue(), i);
         font.computeFloat(CHANNEL_NAMES[i], this.colorEditorX + 14.0F, y + 8.0F, 12.0F, palette.computeInt16());
         font.render(this.colorEditorX + 54.0F, y + 6.0F, w - 88.0F, 4.0F, 2.0F, 1358954495);
         font.render(this.colorEditorX + 54.0F, y + 6.0F, (w - 88.0F) * channel / 255.0F, 4.0F, 2.0F, i == 0 ? -44462 : (i == 1 ? -11151743 : -10710529));
         float knob = this.colorEditorX + 54.0F + (w - 88.0F) * channel / 255.0F;
         font.render2(knob, y + 8.0F, this.colorChannel == i ? 5.0F : 4.0F, palette.computeInt16());
         font.computeFloat(Integer.toString(channel), this.colorEditorX + w - 8.0F, y + 8.0F, 11.5F, palette.computeInt16(), 22.0F, 4);
      }

      font.computeFloat(
         "Click a bar to adjust · Escape to return", this.colorEditorX + 14.0F, this.colorEditorY + h - 16.0F, 11.5F, palette.computeInt17(), w - 26.0F
      );
   }

   private float updatesWidth(float width) {
      return Math.min(460.0F, width - 48.0F);
   }

   private float updatesHeight(float width, float height) {
      return Math.min(height - 48.0F, 330.0F);
   }

   private float[] updatesButtonRow(float width, float height) {
      float w = this.updatesWidth(width);
      float h = this.updatesHeight(width, height);
      float x0 = (width - w) / 2.0F;
      float y0 = (height - h) / 2.0F;
      float bh = 24.0F;
      float gap = 8.0F;
      float bw = (w - 28.0F - 2.0F * gap) / 3.0F;
      return new float[]{x0, y0 + h - bh - 12.0F, bw, bh};
   }

   private void renderUpdates(FontManager font, float mouseX, float mouseY, float width, float height) {
      ColorPalette palette = ColorPalette.getInstance();
      float w = this.updatesWidth(width);
      float h = this.updatesHeight(width, height);
      float x0 = (width - w) / 2.0F;
      float y0 = (height - h) / 2.0F;
      font.render(this.menuCoordinate(0.0F, width), this.menuCoordinate(0.0F, height), width / this.menuScale, height / this.menuScale, 0.0F, -1526266614);
      font.render(x0, y0, w, h, 12.0F, palette.computeInt3(), palette.computeInt4(), true);
      font.computeFloat("Cinder Updates", x0 + 14.0F, y0 + 22.0F, 14.0F, palette.computeInt16(), w - 28.0F);
      String installed = CinderUpdates.currentVersion();
      font.computeFloat(
         "Installed " + (installed.isBlank() ? "unknown" : installed) + " · " + CinderUpdates.statusText()
            + " · " + CinderUpdates.platformLabel(),
         x0 + 14.0F,
         y0 + 40.0F,
         11.5F,
         CinderUpdates.updateAvailable() ? 16763210 : palette.computeInt17(),
         w - 28.0F
      );
      font.render(x0 + 14.0F, y0 + 50.0F, w - 28.0F, 1.0F, 0.0F, palette.computeInt14());
      float listTop = y0 + 62.0F;
      float[] row = this.updatesButtonRow(width, height);
      float listBottom = row[1] - 8.0F;
      String version = CinderUpdates.latestVersion();
      boolean showingRemote = CinderUpdates.changelog() != null && !CinderUpdates.changelog().isBlank();
      String notesTitle = showingRemote
         ? (version.isBlank() ? "Release notes" : "Release notes · v" + version)
         : "What's new in " + (installed.isBlank() ? "this version" : installed);
      font.computeFloat(notesTitle, x0 + 14.0F, listTop + 2.0F, 10.5F, palette.computeInt17(), w - 120.0F);
      font.computeFloat("Escape to return", x0 + w - 14.0F, listTop + 2.0F, 10.5F, palette.computeInt17(), 110.0F, 4);
      listTop += 14.0F;
      String changelog = CinderUpdates.displayChangelog();
      String key = (showingRemote ? "remote:" : "bundled:") + (w - 56.0F) + "|" + changelog.hashCode();
      if (!key.equals(this.updatesLinesKey)) {
         this.updatesLinesKey = key;
         this.updatesLines = this.wrapLines(font, changelog, w - 56.0F, 12.0F);
         this.updatesTextHeight = this.updatesLines.size() * 16.0F + 12.0F;
      }

      float viewHeight = Math.max(24.0F, listBottom - listTop);
      this.updatesScroll = Math.clamp(this.updatesScroll, 0.0F, Math.max(0.0F, this.updatesTextHeight - viewHeight));
      font.render2(x0 + 14.0F, listTop, w - 28.0F, viewHeight, 6.0F, 6.0F, 855638016);
      font.update2();
      font.render(x0 + 14.0F, listTop, w - 28.0F, viewHeight);
      float lineY = listTop + 6.0F - this.updatesScroll;

      for (String line : this.updatesLines) {
         if (lineY + 12.0F >= listTop && lineY <= listBottom) {
            font.computeFloat(line, x0 + 22.0F, lineY + 8.0F, 12.0F, palette.computeInt16(), w - 44.0F);
         }

         lineY += 16.0F;
      }

      font.update3();
      String[] labels = new String[]{"Check now", "Automatic: " + (CinderUpdates.automatic() ? "On" : "Off"), CinderUpdates.downloadActionLabel()};

      for (int i = 0; i < 3; i++) {
         float bx = row[0] + 14.0F + i * (row[2] + 8.0F);
         boolean hover = this.hit(mouseX, mouseY, bx, row[1], row[2], row[3]);
         font.render(bx, row[1], row[2], row[3], 8.0F, palette.computeInt5());
         font.render(bx + 0.5F, row[1] + 0.5F, row[2] - 1.0F, row[3] - 1.0F, 8.0F, 1.0F, hover ? CinderTheme.readable() : -11054743);
         font.computeFloat(labels[i], bx + row[2] / 2.0F, row[1] + row[3] / 2.0F, 12.0F, palette.computeInt16(), row[2] - 12.0F, 2);
      }
   }

   private boolean updatesClick(float x, float y, int button, float width, float height) {
      if (button != 0) {
         return true;
      }

      float[] row = this.updatesButtonRow(width, height);
      String[] labels = new String[]{"check", "automatic", "page"};

      for (int i = 0; i < 3; i++) {
         float bx = row[0] + 14.0F + i * (row[2] + 8.0F);
         if (this.hit(x, y, bx, row[1], row[2], row[3])) {
            switch (labels[i]) {
               case "check":
                  CinderUpdates.checkNow();
                  break;
               case "automatic":
                  CinderUpdates.setAutomatic(!CinderUpdates.automatic());
                  break;
               case "page":
                  CinderUpdates.openReleasePage();
            }

            return true;
         }
      }

      float w = this.updatesWidth(width);
      float h = this.updatesHeight(width, height);
      if (!this.hit(x, y, (width - w) / 2.0F, (height - h) / 2.0F, w, h)) {
         this.updatesOpen = false;
      }

      return true;
   }

   // ---------- Config Manager modal: native dropdown styling, classic manager behavior ----------

   private static final float CONFIGS_ROW_HEIGHT = 44.0F;
   private static final java.time.format.DateTimeFormatter CONFIGS_DATE =
      java.time.format.DateTimeFormatter.ofPattern("MMM d, yy", Locale.ENGLISH)
         .withZone(java.time.ZoneId.systemDefault());

   void setConfigsSource(ConfigsSource source) {
      this.configsSource = source;
      this.refreshConfigs();
   }

   private String footerLabel(int index) {
      if (index == 1 && this.configsSource != null && this.configsActiveName != null && !this.configsActiveName.isBlank()) {
         String name = this.configsActiveName;
         return name.length() > 9 ? name.substring(0, 8) + "…" : name;
      }
      return FOOTER_LABELS[index];
   }

   private String footerTooltip(int index) {
      if (index == 3) {
         if (CinderUpdates.updateAvailable()) return "Update available: " + CinderUpdates.latestVersion() + ". Open release notes.";
         if (CinderUpdates.needsWhatsNew()) return "What's new in " + CinderUpdates.currentVersion() + ".";
         return FOOTER_TOOLTIPS[index];
      }
      if (index == 1 && this.configsSource != null && this.configsActiveName != null && !this.configsActiveName.isBlank()) {
         return "Active profile: " + this.configsActiveName + ". Manage and share configurations.";
      }
      return FOOTER_TOOLTIPS[index];
   }

   boolean configsOpen() { return this.configsOpen; }

   boolean configsEditing() { return this.configsOpen && this.configsField != 0; }

   void openConfigs() {
      this.updatesOpen = false;
      this.configsOpen = true;
      this.configsField = 0;
      this.configsImportMode = false;
      this.configsDanger = null;
      this.configsSearch = "";
      this.configsName = "";
      this.configsImport = "";
      this.configsMessage = "";
      this.configsError = false;
      this.configsScroll = 0.0F;
      this.refreshConfigs();
   }

   private void refreshConfigs() {
      if (this.configsSource == null) return;
      try {
         this.configsItems = this.configsSource.list();
      } catch (Exception failure) {
         this.configsItems = List.of();
         this.configsSay(configsFailureMessage(failure), true);
      }
      String active = this.configsSource.activeId();
      this.configsActiveName = "";
      if (active != null) {
         for (ConfigsSource.Profile p : this.configsItems) {
            if (active.equals(p.id())) { this.configsActiveName = p.name(); break; }
         }
      }
      this.resortConfigs();
      this.pruneConfigsSelection();
      this.clampConfigsScroll();
   }

   // Keep the selection inside the currently visible (filtered) list: a profile hidden by the
   // search filter must not keep driving the right column or the action buttons.
   private void pruneConfigsSelection() {
      String active = this.configsSource == null ? null : this.configsSource.activeId();
      boolean kept = this.configsSelected != null
         && this.configsSorted.stream().anyMatch(p -> p.id().equals(this.configsSelected));
      if (!kept) {
         this.configsSelected = active != null && this.configsSorted.stream().anyMatch(p -> p.id().equals(active))
            ? active
            : this.configsSorted.isEmpty() ? null : this.configsSorted.get(0).id();
      }
   }

   private void resortConfigs() {
      ArrayList<ConfigsSource.Profile> copy = new ArrayList<>(this.configsItems);
      String needle = this.configsSearch.toLowerCase(Locale.ROOT).strip();
      if (!needle.isEmpty()) {
         copy.removeIf(p -> !p.name().toLowerCase(Locale.ROOT).contains(needle));
      }

      if (this.configsRecent) copy.sort((a, b) -> Long.compare(b.updated(), a.updated()));
      else copy.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
      this.configsSorted = List.copyOf(copy);
   }

   private void clampConfigsScroll() {
      float view = Math.max(0.0F, this.configsListViewHeight());
      this.configsScroll = Math.clamp(this.configsScroll, 0.0F,
         Math.max(0.0F, this.configsSorted.size() * 44.0F - view));
   }

   private float configsListViewHeight() {
      if (this.lastHeight < 0.0F) return 156.0F;
      float h = Math.max(Math.min(this.lastHeight - 48.0F, 340.0F), 196.0F);
      boolean compact = this.configsCompact(h);
      float[] a = configsAnchors(compact);
      return Math.max(24.0F, (h - a[9]) - a[8]);
   }

   private static String configsFailureMessage(Exception failure) {
      if (failure instanceof java.nio.file.AccessDeniedException) return "Cinder could not write to the config folder";
      if (failure instanceof java.nio.file.AtomicMoveNotSupportedException) return "The config folder does not support atomic saves";
      if (failure instanceof java.io.IOException) return "Could not read or write the Cinder config files";
      return failure.getMessage() == null ? "Config operation failed" : failure.getMessage();
   }

   private void configsSay(String message, boolean failed) {
      this.configsMessage = message == null ? "" : message;
      this.configsError = failed;
   }

   private interface ConfigsOp { String run() throws Exception; }

   private void runConfigs(ConfigsOp op) {
      try {
         String message = op.run();
         this.configsSay(message, false);
      } catch (Exception failure) {
         if (!(failure instanceof IllegalArgumentException)) {
            org.slf4j.LoggerFactory.getLogger("Cinder").warn("Config Manager operation failed", failure);
         }
         this.configsSay(configsFailureMessage(failure), true);
      }
      this.refreshConfigs();
   }

   private String configsSelectedName() {
      for (ConfigsSource.Profile p : this.configsSorted) {
         if (p.id().equals(this.configsSelected)) return p.name();
      }
      return null;
   }

   private String disableAllSnapshotId() {
      for (ConfigsSource.Profile p : this.configsItems) {
         if (p.name().equalsIgnoreCase("Before disable all")) return p.id();
      }
      return null;
   }

   private void configsRestoreDisableAll() {
      String id = this.disableAllSnapshotId();
      if (id == null) {
         this.configsSay("No Disable all restore point is saved", true);
         return;
      }
      runConfigs(() -> "Restored " + this.configsSource.load(id).name());
   }

   private String configsDate(long updated) {
      return CONFIGS_DATE.format(java.time.Instant.ofEpochMilli(updated));
   }

   private void configsCreate() {
      String name = this.configsName.trim();
      if (name.isEmpty()) {
         this.configsSay("Name your configuration first", true);
         return;
      }
      runConfigs(() -> {
         ConfigsSource.Profile created = this.configsSource.create(name);
         this.configsSelected = created.id();
         this.configsName = "";
         return "Created and activated " + created.name();
      });
   }

   private void configsRename() {
      String name = this.configsName.trim(), id = this.configsSelected;
      if (name.isEmpty()) {
         this.configsSay("Name your configuration first", true);
         return;
      }
      if (id == null) {
         this.configsSay("Select a configuration first", true);
         return;
      }
      runConfigs(() -> {
         ConfigsSource.Profile renamed = this.configsSource.rename(id, name);
         this.configsName = "";
         return "Renamed to " + renamed.name();
      });
   }

   private void configsApply() {
      String id = this.configsSelected;
      if (id == null) {
         this.configsSay("Select a configuration first", true);
         return;
      }
      runConfigs(() -> "Loaded " + this.configsSource.load(id).name());
   }

   private void configsSave() {
      runConfigs(() -> {
         ConfigsSource.Profile saved = this.configsSource.saveCurrent();
         return saved == null ? "Saved current settings" : "Saved " + saved.name();
      });
   }

   private void configsDuplicate() {
      String id = this.configsSelected;
      if (id == null) {
         this.configsSay("Select a configuration first", true);
         return;
      }
      runConfigs(() -> {
         ConfigsSource.Profile copy = this.configsSource.duplicate(id);
         this.configsSelected = copy.id();
         return "Created " + copy.name();
      });
   }

   private void configsDelete() {
      String name = this.configsSelectedName(), id = this.configsSelected;
      if (id == null) {
         this.configsSay("Select a configuration first", true);
         return;
      }
      runConfigs(() -> {
         this.configsSource.delete(id);
         return "Deleted " + name;
      });
   }

   private void configsExport() {
      String id = this.configsSelected;
      if (id == null) {
         this.configsSay("Select a configuration first", true);
         return;
      }
      runConfigs(() -> {
         String code = this.configsSource.export(id);
         net.minecraft.client.MinecraftClient.getInstance().keyboard.setClipboard(code);
         return "Copied " + code.length() + " characters to the clipboard";
      });
   }

   private void configsRunImport() {
      String code = this.configsImport.trim();
      if (code.isEmpty()) {
         this.configsSay("Paste a share code first", true);
         return;
      }
      runConfigs(() -> {
         ConfigsSource.Profile imported = this.configsSource.importAndLoad(code);
         this.configsSelected = imported.id();
         this.configsImportMode = false;
         this.configsImport = "";
         this.configsField = 0;
         return "Imported and loaded " + imported.name();
      });
   }

   private void configsArm(String action) {
      if (action.equals(this.configsDanger)) {
         this.configsDanger = null;
         if (action.equals("delete")) {
            this.configsDelete();
         } else if (action.equals("disableall")) {
            runConfigs(() -> {
               int count = this.disableAllModules();
               return count == 0 ? "All modules were already disabled" : "Disabled " + count + " modules (saved as \"Before disable all\")";
            });
         } else {
            runConfigs(() -> {
               this.configsSource.reset();
               return "Restored Cinder defaults";
            });
         }
      } else {
         this.configsDanger = action;
         this.configsDangerAt = System.nanoTime();
         if (action.equals("delete")) this.configsSay("Click Delete again to confirm", false);
         else if (action.equals("disableall")) this.configsSay("Click Disable all again to save a restore point and turn off all modules", false);
         else if (action.equals("reset")) this.configsSay("Click Reset setup again to restore Cinder defaults", false);
      }
   }

   private int disableAllModules() throws Exception {
      if (this.configsSource == null) throw new IllegalStateException("Config profiles are not available");
      int count = 0;
      for (ModuleCategory category : ModuleCategory.values()) {
         for (Module module : DropdownRegistry.getModules(category)) {
            if (module.isEnabled()) count++;
         }
      }
      if (count == 0) return 0;
      this.configsSource.saveSnapshot("Before disable all");
      for (ModuleCategory category : ModuleCategory.values()) {
         for (Module module : DropdownRegistry.getModules(category)) {
            if (module.isEnabled()) module.setEnabled(false);
         }
      }
      DropdownRegistry.save();
      this.refreshConfigs();
      return count;
   }

   private void configsAppend(int codepoint) {
      String text = switch (this.configsField) {
         case 1 -> this.configsSearch;
         case 2 -> this.configsName;
         default -> this.configsImport;
      };
      int cap = this.configsField == 3 ? 24000 : 48;
      if (text.length() + Character.charCount(codepoint) > cap) return;
      text = text + Character.toString(codepoint);
      if (this.configsField == 1) {
         this.configsSearch = text;
         this.resortConfigs();
         this.pruneConfigsSelection();
         this.clampConfigsScroll();
      } else if (this.configsField == 2) this.configsName = text;
      else this.configsImport = text;
   }

   private String configsFieldText() {
      return switch (this.configsField) {
         case 1 -> this.configsSearch;
         case 2 -> this.configsName;
         default -> this.configsImport;
      };
   }

   private void configsSetFieldText(String value) {
      if (this.configsField == 1) {
         this.configsSearch = value;
         this.resortConfigs();
         this.pruneConfigsSelection();
         this.clampConfigsScroll();
      } else if (this.configsField == 2) this.configsName = value;
      else this.configsImport = value;
   }

   private float[] configsBox(float width, float height) {
      float w = Math.min(560.0F, width - 48.0F);
      float h = Math.min(height - 48.0F, 340.0F);
      // Compact viewports (GUI scale 4+): keep the stacked layout valid instead of inverting the
      // list region; a slightly oversized modal beats an overlapping unusable one.
      h = Math.max(h, 196.0F);
      return new float[] {(width - w) / 2.0F, Math.max(8.0F, (height - h) / 2.0F), w, h};
   }

   private boolean configsCompact(float h) {
      return h < 292.0F;
   }

   // Shared vertical anchors for the Config Manager modal, as offsets from the box top. Both
   // rendering and hit-testing derive from this one table so the two can never drift apart.
   // Order: title, active line, rule, field/label row, name field, button rows 1-3,
   // list top, list bottom (from h), note/message line (from h), share row (from h).
   private static float[] configsAnchors(boolean compact) {
      return compact
         ? new float[] {14.0F, 30.0F, 40.0F, 46.0F, 58.0F, 82.0F, 106.0F, 130.0F, 72.0F, 64.0F, 54.0F, 34.0F}
         : new float[] {22.0F, 40.0F, 50.0F, 62.0F, 76.0F, 108.0F, 138.0F, 168.0F, 120.0F, 124.0F, 112.0F, 62.0F};
   }

   private void renderConfigs(FontManager font, float mouseX, float mouseY, float width, float height) {
      ColorPalette palette = ColorPalette.getInstance();
      if (this.configsDanger != null && System.nanoTime() - this.configsDangerAt > 4000000000L) this.configsDanger = null;
      float[] box = this.configsBox(width, height);
      float x0 = box[0], y0 = box[1], w = box[2], h = box[3];
      boolean compact = this.configsCompact(h);
      float[] a = configsAnchors(compact);
      float fieldH = compact ? 22.0F : 24.0F;
      float nameH = compact ? 20.0F : 24.0F;
      float btnH = compact ? 20.0F : 24.0F;
      font.render(this.menuCoordinate(0.0F, width), this.menuCoordinate(0.0F, height),
         width / this.menuScale, height / this.menuScale, 0.0F, -1526266614);
      font.render(x0, y0, w, h, 12.0F, palette.computeInt3(), palette.computeInt4(), true);
      String snapshotId = this.disableAllSnapshotId();
      float restoreX = x0 + w - 126.0F;
      float restoreY = y0 + 7.0F;
      this.configsButton(font, mouseX, mouseY, restoreX, restoreY, 112.0F, 20.0F,
         "Restore snapshot", snapshotId != null, false);
      font.computeFloat("Config Manager", x0 + 14.0F, y0 + a[0], 14.0F, palette.computeInt16(), w - 154.0F);
      String active = this.configsSource.activeId();
      String activeLine = "No active profile";
      for (ConfigsSource.Profile p : this.configsItems) {
         if (p.id().equals(active)) {
            activeLine = "Active · " + p.name() + " · Autosave on";
            break;
         }
      }
      font.computeFloat(activeLine, x0 + 14.0F, y0 + a[1], 11.5F,
         activeLine.startsWith("Active") ? CinderTheme.readable() : palette.computeInt17(), w - 28.0F);
      font.render(x0 + 14, y0 + a[2], w - 28, 1, 0.0F, palette.computeInt14());

      float leftW = (w - 28.0F) * 43.0F / 100.0F;
      float listX = x0 + 14, listY = y0 + a[8], listBottom = Math.max(listY, y0 + h - a[9]);
      float rightX = listX + leftW + 12, rightW = w - 28 - leftW - 12;

      // left column: search field, sort pill, profile list
      if (compact) {
         this.configsFieldBox(font, palette, listX, y0 + a[3], leftW - 80.0F, fieldH, this.configsField == 1,
            this.configsSearch, "Search configurations");
         this.configsButton(font, mouseX, mouseY, listX + leftW - 76.0F, y0 + a[3], 76.0F, fieldH,
            this.configsRecent ? "Recent" : "A–Z", true, false);
      } else {
         this.configsFieldBox(font, palette, listX, y0 + a[3], leftW, fieldH, this.configsField == 1,
            this.configsSearch, "Search configurations");
         this.configsButton(font, mouseX, mouseY, listX, y0 + 92, leftW, 22,
            this.configsRecent ? "Recent first" : "Name A–Z", true, false);
      }
      float view = Math.max(24.0F, listBottom - listY);
      font.render2(listX, listY, leftW, view, 6, 6, 0x33000000);
      font.update2();
      font.render(listX, listY, leftW, view, 6.0F, palette.computeInt10());
      float rowY = listY + 2.0F - this.configsScroll;
      for (ConfigsSource.Profile p : this.configsSorted) {
         if (rowY + 44.0F >= listY && rowY <= listBottom) {
            boolean chosen = p.id().equals(this.configsSelected);
            boolean hover = !chosen && this.hit(mouseX, mouseY, listX + 4, rowY, leftW - 8, 40.0F);
            boolean isActive = p.id().equals(active);
            font.render(listX + 4, rowY, leftW - 8, 40.0F, 8.0F,
               chosen ? palette.computeInt(0.12F) : hover ? palette.computeInt(0.07F) : palette.computeInt10());
            if (chosen) font.render5(listX + 9, rowY + 10, 2.5F, 20.0F, CinderTheme.readable());
            font.render(listX + 18, rowY + 13, 16, 16, 4.0F, p.accent() | 0xFF000000);
            font.computeFloat(p.name(), listX + 42, rowY + 15, 12.0F, palette.computeInt16(),
               leftW - (isActive ? 116.0F : 76.0F));
            if (isActive) font.computeFloat("Active", listX + leftW - 66, rowY + 15, 10.5F,
               CinderTheme.readable(), 54.0F, 4);
            font.computeFloat(p.enabledCount() + " enabled · " + this.configsDate(p.updated()), listX + 42, rowY + 31,
               10.5F, isActive ? CinderTheme.readable() : palette.computeInt17(), leftW - 56.0F);
         }
         rowY += 44.0F;
      }
      if (this.configsSorted.isEmpty()) font.computeFloat(this.configsSearch.isBlank() ? "No saved profiles" : "No results",
         listX + 10, listY + 12, 11.5F, palette.computeInt17(), leftW - 20.0F);
      font.update3();
      float total = this.configsSorted.size() * 44.0F;
      if (total > view && view > 0) {
         float thumb = Math.max(18.0F, view * view / total);
         float thumbY = listY + (view - thumb) * this.configsScroll / (total - view);
         font.render(listX + leftW - 6, thumbY, 3, thumb, 1.5F, CinderTheme.readable());
      }

      // Selected profile as currently visible in the (filtered) list — drives both the rendered
      // button states and the click gating so the two can never disagree.
      ConfigsSource.Profile entry = null;
      for (ConfigsSource.Profile p : this.configsSorted) {
         if (p.id().equals(this.configsSelected)) {
            entry = p;
            break;
         }
      }
      boolean hasSelection = entry != null;

      // right column: profile actions, or the import flow
      if (this.configsImportMode) {
         font.computeFloat("Import a share code", rightX + 7, y0 + a[3], 10.5F, palette.computeInt17(), rightW - 14.0F);
         this.configsFieldBox(font, palette, rightX, y0 + a[4], rightW, compact ? 20.0F : 26.0F, this.configsField == 3, this.configsImport, "Paste your share code");
         List<String> note = this.wrapLines(font, "Codes include your Cinder friends list. Importing loads the profile.",
            rightW - 14.0F, 10.5F);
         int noteLines = Math.min(2, note.size());
         if (compact) noteLines = Math.min(1, noteLines);
         for (int i = 0; i < noteLines; i++) {
            font.computeFloat(note.get(i), rightX + 7, y0 + a[4] + (compact ? 26.0F : 34.0F) + i * 14, 10.5F, palette.computeInt17(), rightW - 14.0F);
         }
         float halfI = (rightW - 8.0F) / 2.0F;
         this.configsButton(font, mouseX, mouseY, rightX, y0 + a[7], halfI, btnH, "Cancel", true, false);
         this.configsButton(font, mouseX, mouseY, rightX + halfI + 8, y0 + a[7], halfI, btnH, "Import", true, false);
         if (!compact) {
            List<String> hint = this.wrapLines(font,
               "Export copies the selected profile's share code to your clipboard.", rightW - 14.0F, 10.5F);
            for (int i = 0; i < Math.min(2, hint.size()); i++) {
               font.computeFloat(hint.get(i), rightX + 7, y0 + 210 + i * 14, 10.5F, palette.computeInt17(), rightW - 14.0F);
            }
         }
      } else {
         font.computeFloat(entry == null ? "New profile"
               : entry.id().equals(active) ? "Active profile" : "Saved profile",
            rightX + 7, y0 + a[3], 10.5F, palette.computeInt17(), rightW - 14.0F);
         this.configsFieldBox(font, palette, rightX, y0 + a[4], rightW, nameH, this.configsField == 2, this.configsName, "Configuration name");
         boolean hasName = !this.configsName.isBlank();
         float half = (rightW - 8.0F) / 2.0F;
         this.configsButton(font, mouseX, mouseY, rightX, y0 + a[5], half, btnH, "Create config", hasName, false);
         this.configsButton(font, mouseX, mouseY, rightX + half + 8, y0 + a[5], half, btnH, "Rename", hasName && hasSelection, false);
         this.configsButton(font, mouseX, mouseY, rightX, y0 + a[6], half, btnH, "Apply", hasSelection, false);
         this.configsButton(font, mouseX, mouseY, rightX + half + 8, y0 + a[6], half, btnH, "Save config", true, false);
         this.configsButton(font, mouseX, mouseY, rightX, y0 + a[7], half, btnH, "Duplicate", hasSelection, false);
         this.configsButton(font, mouseX, mouseY, rightX + half + 8, y0 + a[7], half, btnH, "Delete", hasSelection,
            "delete".equals(this.configsDanger));
         if (entry != null && !compact) {
            font.computeFloat(entry.enabledCount() + " enabled · " + this.configsDate(entry.updated()),
               rightX + 7, y0 + 200, 10.5F, palette.computeInt17(), rightW - 14.0F);
            if (!entry.description().isBlank()) {
               font.computeFloat(entry.description(), rightX + 7, y0 + 216, 10.5F, palette.computeInt16(), rightW - 14.0F);
            }
         }
      }

      // share note, status message, bottom action row
      if (!compact) font.computeFloat("Share codes include your Cinder friends list.", x0 + 14, y0 + h - a[10], 10.5F,
         palette.computeInt17(), w - 28.0F);
      if (!this.configsMessage.isBlank()) {
         // Compact: the message renders in the left column under the list — a full-width line
         // here would collide with the right column's third button row at short heights.
         List<String> lines = this.wrapLines(font, this.configsMessage, compact ? leftW - 16.0F : w - 28.0F, 11.0F);
         int shown = Math.min(compact ? 1 : 2, lines.size());
         for (int i = 0; i < shown; i++) {
            font.computeFloat(lines.get(i), x0 + 14,
               compact ? listBottom + 2.0F + i * 14.0F : y0 + h - a[10] + 16.0F + i * 14.0F,
               11.0F, this.configsError ? 0xFFFFA8A8 : 0xFFBAE9C5, compact ? leftW - 16.0F : w - 28.0F);
         }
      }
      float shareW = (w - 28 - 24) / 4.0F;
      float shareY = y0 + h - a[11];
      this.configsButton(font, mouseX, mouseY, x0 + 14, shareY, shareW, 26, "Export",
         !this.configsImportMode && hasSelection, false);
      this.configsButton(font, mouseX, mouseY, x0 + 14 + shareW + 8, shareY, shareW, 26, "Import", true, false);
      this.configsButton(font, mouseX, mouseY, x0 + 14 + (shareW + 8) * 2, shareY, shareW, 26, "Disable all",
         !this.configsImportMode, "disableall".equals(this.configsDanger));
      this.configsButton(font, mouseX, mouseY, x0 + 14 + (shareW + 8) * 3, shareY, shareW, 26, "Reset setup",
         !this.configsImportMode, "reset".equals(this.configsDanger));
   }

   private void configsFieldBox(FontManager font, ColorPalette palette, float x, float y, float w, float h,
      boolean focused, String text, String placeholder) {
      font.render2(x, y, w, h, 6, 6, 0x33000000);
      font.render(x, y, w, h, 6.0F, palette.computeInt10());
      font.render(x + .5F, y + .5F, w - 1, h - 1, 6.0F, 1.0F, focused ? CinderTheme.readable() : 0xFF575169);
      String shown = focused ? text + "|" : text;
      if (shown.isBlank()) {
         font.computeFloat(placeholder, x + 8, y + h / 2.0F, 11.5F, palette.computeInt17(), w - 16.0F);
         return;
      }
      while (font.computeFloat(shown, 11.5F) > w - 16 && shown.length() > 1) shown = shown.substring(1);
      font.computeFloat(shown, x + 8, y + h / 2.0F, 11.5F, palette.computeInt16(), w - 16.0F);
   }

   private void configsButton(FontManager font, float mouseX, float mouseY, float x, float y, float w, float h,
      String label, boolean enabled, boolean armed) {
      ColorPalette palette = ColorPalette.getInstance();
      boolean hover = enabled && this.hit(mouseX, mouseY, x, y, w, h);
      font.render(x, y, w, h, 8.0F, palette.computeInt5());
      int border = armed ? dev.cinder.fabric.menu.CinderMenuArt.EMBER : hover ? CinderTheme.readable() : 0xFF575169;
      font.render(x + .5F, y + .5F, w - 1, h - 1, 8.0F, 1.0F, border);
      int labelColor = armed ? dev.cinder.fabric.menu.CinderMenuArt.EMBER : enabled ? palette.computeInt16() : palette.computeInt17();
      font.computeFloat(label, x + w / 2.0F, y + h / 2.0F, 12.0F, labelColor, w - 12.0F, 2);
   }

   private boolean configsClick(float x, float y, int button, float width, float height) {
      if (button != 0) return true;
      float[] box = this.configsBox(width, height);
      float x0 = box[0], y0 = box[1], w = box[2], h = box[3];
      if (!this.hit(x, y, x0, y0, w, h)) {
         if (this.configsDanger != null) this.configsDanger = null;
         else this.configsOpen = false;
         return true;
      }
      float restoreX = x0 + w - 126.0F;
      if (this.hit(x, y, restoreX, y0 + 7.0F, 112.0F, 20.0F)) {
         if (this.disableAllSnapshotId() != null) this.configsRestoreDisableAll();
         return true;
      }
      float leftW = (w - 28.0F) * 43.0F / 100.0F;
      boolean compact = this.configsCompact(h);
      float[] a = configsAnchors(compact);
      float fieldH = compact ? 22.0F : 24.0F;
      float nameH = compact ? 20.0F : 24.0F;
      float btnH = compact ? 20.0F : 24.0F;
      float listX = x0 + 14, listY = y0 + a[8], listBottom = Math.max(listY, y0 + h - a[9]);
      float rightX = listX + leftW + 12, rightW = w - 28 - leftW - 12;

      if (compact) {
         if (this.hit(x, y, listX, y0 + a[3], leftW - 80.0F, fieldH)) {
            this.configsField = 1;
            return true;
         }
         if (this.hit(x, y, listX + leftW - 76.0F, y0 + a[3], 76.0F, fieldH)) {
            this.configsRecent = !this.configsRecent;
            this.resortConfigs();
            return true;
         }
      } else {
         if (this.hit(x, y, listX, y0 + a[3], leftW, fieldH)) {
            this.configsField = 1;
            return true;
         }
         if (this.hit(x, y, listX, y0 + 92, leftW, 22)) {
            this.configsRecent = !this.configsRecent;
            this.resortConfigs();
            return true;
         }
      }
      if (x >= listX && x < listX + leftW && y >= listY && y < listBottom) {
         this.configsField = 0;
         this.configsDanger = null;
         int index = (int) ((y - listY + this.configsScroll) / 44.0F);
         if (index >= 0 && index < this.configsSorted.size()) this.configsSelected = this.configsSorted.get(index).id();
         return true;
      }

      // Selected profile as currently visible in the (filtered) list: actions only fire for a
      // profile the user can actually see, matching the rendered button states.
      ConfigsSource.Profile entry = null;
      for (ConfigsSource.Profile p : this.configsSorted) {
         if (p.id().equals(this.configsSelected)) {
            entry = p;
            break;
         }
      }
      boolean hasSelection = entry != null;

      if (this.configsImportMode) {
         if (this.hit(x, y, rightX, y0 + a[4], rightW, compact ? 20.0F : 26.0F)) {
            this.configsField = 3;
            return true;
         }
         float halfI = (rightW - 8.0F) / 2.0F;
         if (this.hit(x, y, rightX, y0 + a[7], halfI, btnH)) {
            this.configsImportMode = false;
            this.configsImport = "";
            this.configsField = 0;
            return true;
         }
         if (this.hit(x, y, rightX + halfI + 8, y0 + a[7], halfI, btnH)) {
            this.configsRunImport();
            return true;
         }
      } else {
         if (this.hit(x, y, rightX, y0 + a[4], rightW, nameH)) {
            this.configsField = 2;
            return true;
         }
         float half = (rightW - 8.0F) / 2.0F;
         if (this.hit(x, y, rightX, y0 + a[5], half, btnH)) { this.configsCreate(); return true; }
         if (this.hit(x, y, rightX + half + 8, y0 + a[5], half, btnH)) { if (hasSelection) this.configsRename(); return true; }
         if (this.hit(x, y, rightX, y0 + a[6], half, btnH)) { if (hasSelection) this.configsApply(); return true; }
         if (this.hit(x, y, rightX + half + 8, y0 + a[6], half, btnH)) { this.configsSave(); return true; }
         if (this.hit(x, y, rightX, y0 + a[7], half, btnH)) { if (hasSelection) this.configsDuplicate(); return true; }
         if (this.hit(x, y, rightX + half + 8, y0 + a[7], half, btnH)) { if (hasSelection) this.configsArm("delete"); return true; }
      }

      float shareW = (w - 28 - 24) / 4.0F;
      float shareY = y0 + h - a[11];
      if (!this.configsImportMode && this.hit(x, y, x0 + 14, shareY, shareW, 26)) {
         if (hasSelection) this.configsExport();
         return true;
      }
      if (this.hit(x, y, x0 + 14 + shareW + 8, shareY, shareW, 26)) {
         this.configsImportMode = true;
         this.configsField = 3;
         this.configsDanger = null;
         return true;
      }
      if (!this.configsImportMode && this.hit(x, y, x0 + 14 + (shareW + 8) * 2, shareY, shareW, 26)) {
         this.configsArm("disableall");
         return true;
      }
      if (!this.configsImportMode && this.hit(x, y, x0 + 14 + (shareW + 8) * 3, shareY, shareW, 26)) {
         this.configsArm("reset");
         return true;
      }

      this.configsDanger = null;
      this.configsField = 0;
      return true;
   }

   boolean click(float x, float y, int button, float width, float height) {
      if (this.closing) {
         return true;
      }

      if (this.keyCapture != null) {
         return true;
      }

      if (this.textCapture != null && !this.commitDraft()) {
         return true;
      }

      if (this.colorEditor != null) {
         float editorW = width > 0.0F ? Math.min(300.0F, width - 32.0F) : 300.0F;
         if (this.hit(x, y, this.colorEditorX, this.colorEditorY, editorW, 156.0F)) {
            int channel = this.colorChannelAt(y);
            // Only the bar itself is interactive: label/readout clicks share the row's X span,
            // and the row is 28 px tall while the bar is 4 px — so check both axes.
            boolean insideBarX = x >= this.colorEditorX + 54.0F && x <= this.colorEditorX + 54.0F + (editorW - 88.0F);
            boolean insideBarY = false;
            if (channel >= 0) {
               float rowY = this.colorEditorY + 46.0F + channel * 28.0F;
               insideBarY = y >= rowY + 2.0F && y <= rowY + 14.0F;
            }
            if (channel >= 0 && insideBarX && insideBarY) {
               this.colorChannel = channel;
               this.setColorChannel(this.colorChannel, x, width);
            }
         } else {
            this.colorEditor = null;
         }

         return true;
      } else {
         if (this.updatesOpen) {
            return this.updatesClick(x, y, button, width, height);
         }

         if (this.configsOpen) {
            return this.configsClick(x, y, button, width, height);
         }

         if (this.hit(x, y, (width - 280.0F) / 2.0F, this.menuCoordinate(8.0F, height), 280.0F, 32.0F)) {
            if (button == 1 || x >= (width + 220.0F) / 2.0F) {
               this.search("");
            }

            return true;
         } else {
            if (button == 0 && this.footerButtons() > 0) {
               float w = this.footerButtonWidth(width);
               float total = this.footerButtons() * w + (this.footerButtons() - 1) * 10.0F;
               float x0 = (width - total) / 2.0F;
               float y0 = this.menuCoordinate(height - 44.0F + 10.0F, height);

               for (int i = 0; i < this.footerActions.length; i++) {
                  if (this.footerActions[i] != null) {
                     if (this.hit(x, y, x0, y0, w, 26.0F)) {
                        DropdownRegistry.save();
                        this.footerActions[i].run();
                        return true;
                     }

                     x0 += w + 10.0F;
                  }
               }
            }

            for (int i = this.panels.size() - 1; i >= 0; i--) {
               dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel = this.panels.get(i);
               List<Module> modules = this.visibleModules(panel);
               if (this.hit(x, y, panel.x, panel.y, 210.0F, 38.0F)) {
                  if (button == 0 && x > panel.x + 210.0F - 28.0F) {
                     panel.collapsed = !panel.collapsed;
                  } else if (button == 0) {
                     this.dragged = panel;
                     this.dragOffsetX = x - panel.x;
                     this.dragOffsetY = y - panel.y;
                  }

                  return true;
               }

               float clipTop = panel.y + 38.0F;
               float bodyHeight = Math.min(panel.contentHeight(modules), panel.maxBodyHeight(height, this.menuScale)) * panel.fold.getValue();
               if (this.hit(x, y, panel.x, clipTop, 210.0F, bodyHeight)) {
                  float rowY = clipTop + 6.0F - panel.scroll;

                  for (Module module : modules) {
                     if (this.hit(x, y, panel.x + 6.0F, rowY, 198.0F, 30.0F)) {
                        if (button == 0 && this.hit(x, y, panel.x + 210.0F - 40.0F, rowY + 4.0F, 14.0F, 22.0F)) {
                           DropdownRegistry.toggleFavorite(module);
                           return true;
                        }

                        if (button != 1 && !(x > panel.x + 210.0F - 24.0F)) {
                           module.toggle();
                           DropdownRegistry.save();
                        } else {
                           if (!panel.expandedModules.add(module)) {
                              panel.expandedModules.remove(module);
                           }

                           this.keyCapture = null;
                           this.textCapture = null;
                        }

                        return true;
                     }

                     rowY += 33.0F;
                     if (panel.expandedModules.contains(module)) {
                        float drawerStart = rowY;
                        if (this.hit(x, y, panel.x + 6.0F + 198.0F - 118.0F, rowY + 9.0F, 42.0F, 22.0F)) {
                           this.resetModule(module);
                           return true;
                        }
                        if (this.hit(x, y, panel.x + 6.0F, rowY, 198.0F, 34.0F)) {
                           this.keyCapture = module;
                           return true;
                        }

                        rowY += 39.0F;
                        String group = null;

                        for (Setting<?> setting : module.getSettings()) {
                           if (setting.isVisible() && setting != module.getKeybindSetting()) {
                              String next = this.groupFor(setting);
                              if (!next.equals(group)) {
                                 group = next;
                                 rowY += 21.0F;
                              }

                              float settingH = this.settingHeight(setting);
                              if (this.hit(x, y, panel.x + 12.0F, rowY, 186.0F, settingH)) {
                                 this.clickSetting(setting, panel, x, y, rowY, button);
                                 return true;
                              }

                              rowY += settingH + 5.0F;
                           }
                        }

                        rowY = drawerStart + this.drawerHeight(module);
                     }

                     rowY += 3.0F;
                  }
               }
            }

            return button != 0 || !(x < 0.0F) && !(y < 0.0F)
               ? button == 0 && this.hit(x, y, (width - 280.0F) / 2.0F, this.menuCoordinate(8.0F, height), 280.0F, 32.0F)
               : false;
         }
      }
   }

   private void clickSetting(Setting<?> setting, dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel, float x, float y, float rowY, int button) {
      if (setting instanceof BooleanSetting value) {
         value.toggle();
      } else if (setting instanceof ChoiceSetting value && !value.getChoices().isEmpty()) {
         int delta = button == 1 ? -1 : 1;
         value.setValue((String)value.getChoices().get(Math.floorMod(value.getChoices().indexOf(value.getValue()) + delta, value.getChoices().size())));
      } else if (setting instanceof NumberSetting value) {
         if (y >= rowY + 24.0F) {
            this.draggedNumber = value;
            this.sliderPanel = panel;
            this.setNumberFromMouse(value, panel, x);
            return;
         }

         value.setNumber((Double)value.getValue() + value.getStep() * (button == 1 ? -1 : 1));
      } else if (setting instanceof ColorSetting color) {
         if (button != 1) {
            this.colorEditor = color;
            this.colorChannel = -1;
            return;
         }

         color.resetToDefault();
      } else if (setting instanceof StringSetting text) {
         this.textCapture = text;
         this.draft = (String)text.getValue();
         this.rejected = false;
         return;
      }

      DropdownRegistry.save();
   }

   private void setNumberFromMouse(NumberSetting setting, dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel, float mouseX) {
      float bx = panel.x + 12.0F + 9.0F;
      float bw = 168.0F;
      setting.setFraction((mouseX - bx) / bw);
   }

   boolean drag(double x, double y, double width, double height) {
      if (this.closing) {
         return true;
      }

      if (this.colorEditor != null && this.colorChannel >= 0) {
         this.setColorChannel(this.colorChannel, (float)x, (float)width);
         return true;
      }

      if (this.draggedNumber != null) {
         if (this.sliderPanel != null) {
            this.setNumberFromMouse(this.draggedNumber, this.sliderPanel, (float)x);
         }

         return true;
      } else {
         if (this.dragged == null) {
            return false;
         }

         float minX = this.menuCoordinate(0.0F, (float)width);
         float maxX = this.menuCoordinate((float)width - 210.0F * this.menuScale, (float)width);
         float minY = this.menuCoordinate(8.0F, (float)height) + 40.0F;
         float maxY = Math.max(minY, this.menuCoordinate((float)height - 44.0F, (float)height) - 38.0F - 60.0F);
         this.dragged.x = Math.clamp((float)x - this.dragOffsetX, minX, maxX);
         this.dragged.y = Math.clamp((float)y - this.dragOffsetY, minY, maxY);
         return true;
      }
   }

   void release() {
      if (this.draggedNumber != null || this.colorChannel >= 0) {
         DropdownRegistry.save();
      }

      this.sliderPanel = null;
      this.dragged = null;
      this.draggedNumber = null;
      this.colorChannel = -1;
   }

   boolean scroll(double x, double y, double amount, float width, float height) {
      if (!this.closing && this.colorEditor == null && this.keyCapture == null) {
         if (this.updatesOpen) {
            this.updatesScroll -= (float)amount * 32.0F;
            return true;
         }

         if (this.configsOpen) {
            this.configsScroll -= (float)amount * 32.0F;
            this.clampConfigsScroll();
            return true;
         }

         for (int i = this.panels.size() - 1; i >= 0; i--) {
            dev.cinder.dropdown.client.ui.DropdownPanelMenu.Panel panel = this.panels.get(i);
            List<Module> modules = this.visibleModules(panel);
            if (!panel.collapsed) {
               float body = Math.min(panel.contentHeight(modules), panel.maxBodyHeight(height, this.menuScale)) * panel.fold.getValue();
               if (this.hit((float)x, (float)y, panel.x, panel.y + 38.0F, 210.0F, body)) {
                  float max = Math.max(0.0F, panel.contentHeight(modules) - body);
                  panel.scroll = Math.clamp(panel.scroll - (float)amount * 32.0F, 0.0F, max);
                  return true;
               }
            }
         }

         return false;
      } else {
         return true;
      }
   }

   boolean mouseButton(int button) {
      if (this.closing) {
         return true;
      }

      if (this.keyCapture == null) {
         return false;
      }

      KeybindSetting bind = this.keyCapture.getKeybindSetting();
      bind.setValue(button);
      this.keyCapture = null;
      DropdownRegistry.save();
      return true;
   }

   boolean keyPressed(int key) {
      if (this.closing) {
         return true;
      }

      if (this.colorEditor != null) {
         if (key == 256 || key == 259) {
            this.colorEditor = null;
         }

         return true;
      } else if (this.updatesOpen) {
         if (key == 256) {
            this.updatesOpen = false;
         }

         return true;
      } else if (this.configsOpen) {
         if (key == 256) {
            if (this.configsDanger != null) this.configsDanger = null;
            else if (this.configsField != 0) this.configsField = 0;
            else if (this.configsImportMode) this.configsImportMode = false;
            else this.configsOpen = false;
         } else if (this.configsField != 0) {
            if (key == 259) this.configsSetFieldText(withoutLast(this.configsFieldText()));
            else if (key == 260) this.configsSetFieldText("");
            else if (key == 257 || key == 335) {
               if (this.configsField == 2) this.configsCreate();
               else if (this.configsField == 3) this.configsRunImport();
            }
         } else if (!this.configsSorted.isEmpty() && (key == 265 || key == 264)) {
            int current = -1;
            for (int i = 0; i < this.configsSorted.size(); i++) {
               if (this.configsSorted.get(i).id().equals(this.configsSelected)) {
                  current = i;
                  break;
               }
            }

            int next = Math.clamp(current + (key == 265 ? -1 : 1), 0, this.configsSorted.size() - 1);
            if (next != current) {
               this.configsSelected = this.configsSorted.get(next).id();
               this.configsDanger = null;
               float view = this.configsListViewHeight();
               float rowTop = next * 44.0F;
               if (rowTop < this.configsScroll) this.configsScroll = rowTop;
               else if (rowTop + 44.0F > this.configsScroll + view) {
                  this.configsScroll = Math.max(0.0F, rowTop + 44.0F - view);
               }
            }
         }

         return true;
      } else if (this.keyCapture != null) {
         KeybindSetting bind = this.keyCapture.getKeybindSetting();
         if (key == 259) {
            this.keyCapture = null;
         } else {
            bind.setValue(key == 256 ? -1 : key);
            this.keyCapture = null;
            DropdownRegistry.save();
         }

         return true;
      } else if (this.textCapture == null) {
         if (key == 259 && !this.query.isEmpty()) {
            this.search(withoutLast(this.query));
            return true;
         } else if (key == 261) {
            this.search("");
            return true;
         } else {
            return false;
         }
      } else {
         if (key == 256) {
            this.cancelDraft();
         } else if (key == 257 || key == 335) {
            this.commitDraft();
         } else if (key == 259) {
            this.draft = withoutLast(this.draft);
            this.rejected = false;
         } else if (key == 261) {
            this.draft = "";
            this.rejected = false;
         }

         return true;
      }
   }

   private static String withoutLast(String value) {
      return value.isEmpty() ? value : value.substring(0, value.offsetByCodePoints(value.length(), -1));
   }

   private void cancelDraft() {
      this.textCapture = null;
      this.draft = "";
      this.rejected = false;
   }

   private boolean commitDraft() {
      if (!((String)this.textCapture.getValue()).equals(this.draft)) {
         if (!this.textCapture.commit(this.draft)) {
            this.rejected = true;
            return false;
         }

         DropdownRegistry.save();
      }

      this.cancelDraft();
      return true;
   }

   boolean editingText() {
      return this.textCapture != null;
   }

   boolean paste(String text) {
      if (this.textCapture != null && !this.closing) {
         if (text.length() <= this.textCapture.getMaxLength() - this.draft.length() && !text.codePoints().anyMatch(Character::isISOControl)) {
            this.draft = this.draft + text;
            this.rejected = false;
         } else {
            this.rejected = true;
         }

         return true;
      } else if (this.configsEditing()) {
         if (!text.codePoints().anyMatch(Character::isISOControl)) {
            for (int offset = 0; offset < text.length(); ) {
               int codepoint = text.codePointAt(offset);
               this.configsAppend(codepoint);
               offset += Character.charCount(codepoint);
            }
         }

         return true;
      } else {
         return false;
      }
   }

   boolean charTyped(int codepoint) {
      if (!this.closing && this.keyCapture == null && this.colorEditor == null) {
         if (Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint) && (codepoint < 55296 || codepoint > 57343)) {
            if (this.configsOpen) {
               if (this.configsField == 0) this.configsField = 1;
               this.configsAppend(codepoint);
               return true;
            } else if (this.textCapture != null) {
               if (this.draft.length() + Character.charCount(codepoint) <= this.textCapture.getMaxLength()) {
                  this.draft = this.draft + Character.toString(codepoint);
                  this.rejected = false;
               }

               return true;
            } else {
               if (this.query.length() + Character.charCount(codepoint) > 40) {
                  return false;
               }

               this.search(this.query + Character.toString(codepoint));
               return true;
            }
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   boolean searching() {
      return !this.query.isEmpty();
   }

   boolean capturesInput() {
      return this.closing || this.keyCapture != null || this.textCapture != null || this.colorEditor != null || this.configsOpen;
   }

   private void resetModule(Module module) {
      for (Setting<?> setting : module.getSettings()) {
         setting.resetToDefault();
      }
      KeybindSetting bind = module.getKeybindSetting();
      if (bind != null) bind.resetToDefault();
      DropdownRegistry.save();
   }

   private void setColorChannel(int channel, float mouseX, float width) {
      float w = Math.min(300.0F, width - 32.0F);
      float barX = this.colorEditorX + 54.0F;
      float barW = w - 88.0F;
      int value = Math.round(Math.clamp((mouseX - barX) / barW, 0.0F, 1.0F) * 255.0F);
      int color = this.colorEditor.getValue();
      int shift = 16 - channel * 8;
      this.colorEditor.setValue(color & ~(255 << shift) | value << shift);
   }

   private int colorChannelAt(float y) {
      int row = (int)Math.floor((y - this.colorEditorY - 40.0F) / 28.0F);
      return row >= 0 && row < 3 ? row : -1;
   }

   private int colorChannel(int color, int channel) {
      return color >>> 16 - channel * 8 & 0xFF;
   }

   private boolean hit(float x, float y, float left, float top, float w, float h) {
      return x >= left && x <= left + w && y >= top && y <= top + h;
   }

   private final class Panel {
      final String title;
      final String iconId;
      final List<Module> modules;
      final boolean favorites;
      final float slotHeight;
      String previousFilter;
      int lastCount = -1;
      String countLabel;
      List<Module> filtered;
      final TweenValue hover = new TweenValue(180.0F, 0.0F, Easing.OUT_QUART);
      final TweenValue fold = new TweenValue(280.0F, 1.0F, Easing.OUT_QUART);
      final Map<Module, TweenValue> rowHover = new IdentityHashMap<>();
      final Map<Module, TweenValue> rowExpand = new IdentityHashMap<>();
      final Set<Module> expandedModules = new HashSet<>();
      float x;
      float y;
      float scroll;
      boolean collapsed;

      Panel(dev.cinder.dropdown.client.ui.DropdownPanelMenu.PanelGroup group, float x, float y, float slotHeight) {
         this.title = group.title();
         this.iconId = group.iconId();
         this.modules = group.categories().stream().flatMap(category -> DropdownRegistry.getModules(category).stream()).toList();
         this.favorites = group == dev.cinder.dropdown.client.ui.DropdownPanelMenu.FAVORITES_GROUP;
         this.slotHeight = slotHeight;
         this.x = x;
         this.y = y;
      }

      float maxBodyHeight(float screenHeight, float scale) {
         float visibleBottom = screenHeight / 2.0F + (screenHeight - 44.0F - screenHeight / 2.0F) / scale;
         return Math.max(0.0F, Math.min(this.slotHeight, visibleBottom - this.y) - 38.0F);
      }

      float contentHeight(List<Module> modules) {
         if (modules.isEmpty()) {
            return 32.0F;
         }

         float height = 12.0F + modules.size() * 36.0F;

         for (Module module : modules) {
            if (this.expandedModules.contains(module)) {
               height += DropdownPanelMenu.this.drawerHeight(module);
            }
         }

         return height;
      }
   }

   private record PanelGroup(String title, String iconId, List<ModuleCategory> categories) {
   }
}

