package de.jost_net.JVerein.gui.navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;

import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.BuchungListeView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.Navigation;
import de.willuhn.jameica.gui.extension.ExtensionRegistry;
import de.willuhn.jameica.gui.util.SWTUtil;
import de.willuhn.jameica.plugin.Manifest;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Config;

// SWT needs a graphical desktop, which is not available in headless builds.
@EnabledIfSystemProperty(named = "jverein.swt.tests", matches = "true")
class NavigationShortcutSwtTest
{
  @Test
  void publicNavigationSelectOpensAndSelectsEntry(@TempDir Path tempDir)
      throws Exception
  {
    Config config = mock(Config.class);
    when(config.getConfigDir()).thenReturn(tempDir.toString());
    Display display = new Display();
    try (MockedStatic<Application> application = Mockito.mockStatic(Application.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      try (MockedStatic<GUI> gui = Mockito.mockStatic(GUI.class);
          MockedStatic<SWTUtil> swt = Mockito.mockStatic(SWTUtil.class);
          MockedStatic<ExtensionRegistry> extensions = Mockito.mockStatic(ExtensionRegistry.class))
      {
        gui.when(GUI::getDisplay).thenReturn(display);
        JVereinNavigationItem root = new JVereinNavigationItem(null, "Root", null);
        JVereinNavigationItem folder = new JVereinNavigationItem(root, "Ordner", null);
        JVereinShortcutNavigationItem entry = new JVereinShortcutNavigationItem(
            folder, "Buchungen", BuchungListeView.class, null);
        root.addChild(folder);
        folder.addChild(entry);
        Manifest manifest = mock(Manifest.class);
        when(manifest.getNavigation()).thenReturn(root);
        application.when(Application::getManifest).thenReturn(manifest);

        BuchungListeView view = mock(BuchungListeView.class);
        JVereinTablePart table = mock(JVereinTablePart.class);
        when(view.getMainTable()).thenReturn(table);
        when(table.focus()).thenReturn(true);
        gui.when(GUI::getCurrentView).thenReturn(view);

        Shell shell = new Shell(display);
        try
        {
          Navigation navigation = new Navigation();
          navigation.paint(shell);
          gui.when(GUI::getNavigation).thenReturn(navigation);
          Tree tree = (Tree) ((Composite) shell.getChildren()[0])
              .getChildren()[0];
          TreeItem rootItem = tree.getItem(0);
          TreeItem folderItem = rootItem.getItem(0);
          TreeItem target = folderItem.getItem(0);
          rootItem.setExpanded(false);
          folderItem.setExpanded(false);

          new NavigationShortcutAction(BuchungListeView.class).handleAction(null);

          gui.verify(() -> GUI.startView(BuchungListeView.class, null));
          assertEquals(1, tree.getSelectionCount());
          assertSame(target, tree.getSelection()[0]);
          assertTrue(rootItem.getExpanded());
          assertTrue(folderItem.getExpanded());
          Mockito.verify(table).focus();
        }
        finally
        {
          shell.dispose();
        }
      }
    }
    finally
    {
      display.dispose();
    }
  }
}
