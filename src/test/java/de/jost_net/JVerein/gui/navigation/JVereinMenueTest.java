package de.jost_net.JVerein.gui.navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.action.AbrechnungAction;
import de.jost_net.JVerein.gui.action.MitgliedDetailAction;
import de.jost_net.JVerein.gui.action.NewAction;
import de.willuhn.jameica.gui.Item;
import de.willuhn.jameica.gui.MenuItem;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Config;
import org.junit.jupiter.api.io.TempDir;

class JVereinMenueTest
{
  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void keepsOnlyNewEntryShortcuts(boolean documentStorage, @TempDir Path tempDir)
      throws Exception
  {
    MenuItem root = mock(MenuItem.class);
    Config config = mock(Config.class);
    Mockito.when(config.getConfigDir()).thenReturn(tempDir.toString());
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class);
        MockedStatic<Einstellungen> settings = Mockito
            .mockStatic(Einstellungen.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      settings.when(() -> Einstellungen.getEinstellung(Mockito.any(Property.class)))
          .thenReturn(false);
      settings.when(() -> Einstellungen.getEinstellung(Property.DOKUMENTENSPEICHERUNG))
          .thenReturn(documentStorage);

      new JVereinMenue().extend(root);

      ArgumentCaptor<Item> items = ArgumentCaptor.forClass(Item.class);
      verify(root, Mockito.atLeastOnce()).addChild(items.capture());
      Set<String> expectedShortcuts = Set.of("ALT+M", "ALT+B", "ALT+A");
      Map<String, MenuItem> shortcuts = new HashMap<>();
      for (Item child : items.getAllValues())
      {
        if (child instanceof MenuItem item)
        {
          String shortcut = item.getShortcut();
          if (shortcut != null && shortcut.startsWith("CTRL+ALT"))
          {
            assertNull(shortcuts.put(shortcut, item),
                "Unerwarteter globaler Shortcut: " + shortcut);
          }
          else if (shortcut != null && expectedShortcuts.contains(shortcut))
          {
            assertNull(shortcuts.put(shortcut, item),
                "Shortcut mehrfach vergeben: " + shortcut);
          }
        }
      }

      assertEquals(expectedShortcuts, shortcuts.keySet());
      assertInstanceOf(MitgliedDetailAction.class, shortcuts.get("ALT+M").getAction());
      assertInstanceOf(NewAction.class, shortcuts.get("ALT+B").getAction());
      assertInstanceOf(AbrechnungAction.class, shortcuts.get("ALT+A").getAction());
    }
  }
}
