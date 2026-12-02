package de.jost_net.JVerein.gui.parts;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Path;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Config;

class JVereinTablePartTest
{
  @Test
  void setsTableContainerFirstInParentTabOrder(@TempDir Path tempDir)
      throws Exception
  {
    Config config = mock(Config.class);
    when(config.getConfigDir()).thenReturn(tempDir.toString());
    JVereinTablePart part;
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      part = Mockito.mock(JVereinTablePart.class, Mockito.CALLS_REAL_METHODS);
    }

    Control control = mock(Control.class);
    Composite tableContainer = mock(Composite.class);
    Composite parent = mock(Composite.class);
    Control filter = mock(Control.class);
    Control buttons = mock(Control.class);
    when(control.getParent()).thenReturn(tableContainer);
    when(tableContainer.getParent()).thenReturn(parent);
    when(parent.getTabList()).thenReturn(new Control[] { filter, buttons });
    when(parent.getChildren())
        .thenReturn(new Control[] { filter, tableContainer, buttons });

    Field field = JVereinTablePart.class.getDeclaredField("tableControl");
    field.setAccessible(true);
    field.set(part, control);

    part.setFirstInTabOrder();

    verify(parent).setTabList(new Control[] { tableContainer, filter, buttons });
  }
}
