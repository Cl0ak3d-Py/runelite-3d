package com.meatparker.terrainnpcmarkers;

import com.meatparker.terrainnpcmarkers.NpcStyleProfile.AttachedRing;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.colorpicker.ColorPickerManager;
import net.runelite.client.ui.components.colorpicker.RuneliteColorPicker;

public class TerrainNpcPanel extends PluginPanel
{
	private static final int BUNDLED_SEARCH_RESULT_LIMIT = 30;

	private static final class ScrollablePanel extends JPanel implements Scrollable
	{
		private ScrollablePanel()
		{
			super(new BorderLayout());
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return Math.max(1, (orientation == SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width) - 16);
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}

	private static final class MetadataBadge extends JLabel
	{
		private MetadataBadge(String text)
		{
			super(text);
			setFont(FontManager.getRunescapeSmallFont().deriveFont(Font.BOLD));
			setForeground(Color.WHITE);
			setBorder(new EmptyBorder(3, 6, 3, 6));
			setToolTipText(text);
		}

		@Override
		protected void paintComponent(java.awt.Graphics graphics)
		{
			Graphics2D g2 = (Graphics2D) graphics.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(new Color(35, 35, 35));
			g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
			g2.dispose();
			super.paintComponent(graphics);
		}
	}

	private static class SelectorEntry
	{
		final String label;
		final NpcPresets.CatalogEntry catalogEntry;
		final MonsterIndex.Entry monsterEntry;
		String savedProfileId;
		final boolean sectionHeader;

		SelectorEntry(String label, NpcPresets.CatalogEntry catalogEntry, String savedProfileId)
		{
			this(label, catalogEntry, savedProfileId, null);
		}

		SelectorEntry(
			String label,
			NpcPresets.CatalogEntry catalogEntry,
			String savedProfileId,
			MonsterIndex.Entry monsterEntry)
		{
			this.label = label;
			this.catalogEntry = catalogEntry;
			this.savedProfileId = savedProfileId;
			this.monsterEntry = monsterEntry;
			this.sectionHeader = false;
		}

		SelectorEntry(String header)
		{
			this.label = header;
			this.catalogEntry = null;
			this.monsterEntry = null;
			this.savedProfileId = null;
			this.sectionHeader = true;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	private static class HeaderOption
	{
		final String label;
		final String header;

		HeaderOption(String label, String header)
		{
			this.label = label;
			this.header = header;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	private static class PresetDropdownItem
	{
		final String label;
		final RingPreset preset;

		PresetDropdownItem(String label, RingPreset preset)
		{
			this.label = label;
			this.preset = preset;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	private final GroundNpcHighlightPlugin plugin;
	private final ColorPickerManager colorPickerManager;

	private final JTextField newNpcInput = new JTextField();
	private final JComboBox<HeaderOption> headerAssignmentCombo = new JComboBox<>();
	private final JComboBox<SelectorEntry> npcSelectorCombo = new JComboBox<>();
	private final JButton moveSelectedButton = new JButton("Move Selected");

	private final JPanel inspectorContainer = new JPanel();
	private final MarkerPreviewCanvas previewCanvas = new MarkerPreviewCanvas();

	private String activeProfileId = null;
	private int activePreviewTileSize = 1;
	private MetadataBadge activeFootprintBadge;
	private SelectorEntry lastSelectedSelectorEntry;
	private boolean suppressEvents = false;

	public TerrainNpcPanel(GroundNpcHighlightPlugin plugin, ColorPickerManager colorPickerManager)
	{
		super(false);
		this.plugin = plugin;
		this.colorPickerManager = colorPickerManager;

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel root = new JPanel();
		root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
		root.setBackground(ColorScheme.DARK_GRAY_COLOR);
		root.setBorder(new EmptyBorder(8, 8, 8, 8));

		addFullWidth(root, buildHeader());
		root.add(Box.createVerticalStrut(6));
		addFullWidth(root, buildSection2Selector());
		root.add(Box.createVerticalStrut(8));

		inspectorContainer.setLayout(new BoxLayout(inspectorContainer, BoxLayout.Y_AXIS));
		inspectorContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);
		addFullWidth(root, inspectorContainer);

		ScrollablePanel northWrapper = new ScrollablePanel();
		northWrapper.setBackground(ColorScheme.DARK_GRAY_COLOR);
		northWrapper.add(root, BorderLayout.NORTH);

		JScrollPane scrollPane = new JScrollPane(northWrapper);
		scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.setBorder(null);
		scrollPane.getVerticalScrollBar().setUnitIncrement(16);
		add(scrollPane, BorderLayout.CENTER);

		rebuild();
	}

	public void focusProfile(String profileId)
	{
		this.activeProfileId = profileId;
		rebuild();
	}

	public void rebuild()
	{
		SwingUtilities.invokeLater(() -> {
			suppressEvents = true;
			try
			{
				refreshHeaderAssignmentCombo();
				refreshNpcDropdown();
				rebuildInspector();
			}
			finally
			{
				suppressEvents = false;
			}
			revalidate();
			repaint();
		});
	}
	private JPanel buildHeader()
	{
		JPanel header = new JPanel();
		header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
		header.setBackground(ColorScheme.DARK_GRAY_COLOR);
		JLabel banner = createBannerLabel();
		header.add(banner);

		return header;
	}

	private JLabel createBannerLabel()
	{
		try (InputStream stream = getClass().getResourceAsStream("/banner.png"))
		{
			if (stream == null)
			{
				throw new IllegalStateException("Missing sidebar banner resource: /banner.png");
			}

			BufferedImage source = ImageIO.read(stream);
			if (source == null)
			{
				throw new IllegalStateException("Unable to read sidebar banner resource: /banner.png");
			}

			int width = 200;
			int height = Math.max(1, (int) Math.round(source.getHeight() * (width / (double) source.getWidth())));
			BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = scaled.createGraphics();
			try
			{
				graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				graphics.drawImage(source, 0, 0, width, height, null);
			}
			finally
			{
				graphics.dispose();
			}

			JLabel banner = new JLabel(new ImageIcon(scaled));
			banner.setAlignmentX(Component.CENTER_ALIGNMENT);
			return banner;
		}
		catch (IOException ex)
		{
			throw new IllegalStateException("Unable to load sidebar banner resource: /banner.png", ex);
		}
	}

	private JPanel buildSection2Selector()
	{
		JPanel box = new JPanel();
		box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(6, 6, 6, 6)
		));

		JLabel lbl = new JLabel("1. NPC Selection");
		lbl.setFont(FontManager.getRunescapeBoldFont());
		lbl.setForeground(ColorScheme.BRAND_ORANGE);
		addFullWidth(box, lbl);
		box.add(Box.createVerticalStrut(4));

		JLabel addLabel = new JLabel("Add New NPC (ID or Name)");
		addLabel.setFont(FontManager.getRunescapeSmallFont());
		addLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		addFullWidth(box, addLabel);

		newNpcInput.setToolTipText("Enter an NPC ID, id:1234, a name, or a *wildcard* pattern");
		newNpcInput.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent event)
			{
				refreshSearchResults();
			}

			@Override
			public void removeUpdate(DocumentEvent event)
			{
				refreshSearchResults();
			}

			@Override
			public void changedUpdate(DocumentEvent event)
			{
				refreshSearchResults();
			}
		});
		addFullWidth(box, newNpcInput);
		box.add(Box.createVerticalStrut(4));

		JLabel headerAssignmentLabel = new JLabel("Section (optional)");
		headerAssignmentLabel.setFont(FontManager.getRunescapeSmallFont());
		headerAssignmentLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		addFullWidth(box, headerAssignmentLabel);

		headerAssignmentCombo.setFont(FontManager.getRunescapeSmallFont());
		headerAssignmentCombo.setPrototypeDisplayValue(new HeaderOption("No Header", null));
		setComboBoxMaximumWidth(headerAssignmentCombo);
		addFullWidth(box, headerAssignmentCombo);
		box.add(Box.createVerticalStrut(4));

		JPanel addActions = new JPanel(new GridLayout(1, 2, 4, 0));
		addActions.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		JButton addNpcButton = new JButton("Add NPC");
		addNpcButton.setFont(FontManager.getRunescapeSmallFont());
		addNpcButton.setFocusable(false);
		addNpcButton.addActionListener(e -> addNpcFromInput());
		addActions.add(addNpcButton);

		moveSelectedButton.setFont(FontManager.getRunescapeSmallFont());
		moveSelectedButton.setFocusable(false);
		moveSelectedButton.addActionListener(e -> moveSelectedNpc());
		addActions.add(moveSelectedButton);
		addFullWidth(box, addActions);
		box.add(Box.createVerticalStrut(4));

		JPanel sectionActions = new JPanel(new GridLayout(1, 2, 4, 0));
		sectionActions.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		JButton addSectionButton = new JButton("+ Section");
		addSectionButton.setFont(FontManager.getRunescapeSmallFont());
		addSectionButton.setFocusable(false);
		addSectionButton.addActionListener(e -> addNpcSection());
		sectionActions.add(addSectionButton);

		JButton deleteSectionButton = new JButton("- Section");
		deleteSectionButton.setFont(FontManager.getRunescapeSmallFont());
		deleteSectionButton.setFocusable(false);
		deleteSectionButton.addActionListener(e -> deleteNpcSection());
		sectionActions.add(deleteSectionButton);
		addFullWidth(box, sectionActions);
		box.add(Box.createVerticalStrut(6));

		JLabel loadLabel = new JLabel("Load Preset / NPC");
		loadLabel.setFont(FontManager.getRunescapeSmallFont());
		loadLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		addFullWidth(box, loadLabel);

		npcSelectorCombo.setFont(FontManager.getRunescapeSmallFont());
		npcSelectorCombo.setPrototypeDisplayValue(new SelectorEntry("General Graardor", null, null));
		setComboBoxMaximumWidth(npcSelectorCombo);
		npcSelectorCombo.setRenderer(new DefaultListCellRenderer()
		{
			@Override
			public Component getListCellRendererComponent(
				JList<?> list,
				Object value,
				int index,
				boolean isSelected,
				boolean cellHasFocus)
			{
				JLabel label = (JLabel) super.getListCellRendererComponent(
					list, value, index, isSelected, cellHasFocus);
				boolean section = value instanceof SelectorEntry && ((SelectorEntry) value).sectionHeader;
				label.setEnabled(!section);
				if (section)
				{
					label.setForeground(ColorScheme.BRAND_ORANGE);
					label.setFont(FontManager.getRunescapeBoldFont());
				}
				else
				{
					label.setFont(FontManager.getRunescapeSmallFont());
				}
				return label;
			}
		});
		npcSelectorCombo.addActionListener(e -> {
			if (suppressEvents)
			{
				return;
			}
			SelectorEntry entry = (SelectorEntry) npcSelectorCombo.getSelectedItem();
			if (entry == null)
			{
				return;
			}
			if (entry.sectionHeader)
			{
				suppressEvents = true;
				try
				{
					npcSelectorCombo.setSelectedItem(lastSelectedSelectorEntry);
				}
				finally
				{
					suppressEvents = false;
				}
				return;
			}

			lastSelectedSelectorEntry = entry;
			moveSelectedButton.setEnabled(true);
			if (entry.monsterEntry != null)
			{
				NpcStyleProfile p = plugin.getOrCreateProfileForMonster(entry.monsterEntry, selectedHeader());
				entry.savedProfileId = p.getId();
				activeProfileId = p.getId();
			}
			else if (entry.savedProfileId != null)
			{
				activeProfileId = entry.savedProfileId;
			}
			else if (entry.catalogEntry != null)
			{
				NpcStyleProfile p = plugin.getOrCreateProfileForCatalog(entry.catalogEntry);
				activeProfileId = p.getId();
			}
			rebuildInspector();
		});
		addFullWidth(box, npcSelectorCombo);
		moveSelectedButton.setEnabled(false);

		return box;
	}

	private void refreshHeaderAssignmentCombo()
	{
		HeaderOption selected = (HeaderOption) headerAssignmentCombo.getSelectedItem();
		String previousHeader = selected != null ? selected.header : null;
		headerAssignmentCombo.removeAllItems();
		headerAssignmentCombo.addItem(new HeaderOption("No Header", null));
		int selectedIndex = 0;
		for (String header : plugin.getNpcHeaders())
		{
			headerAssignmentCombo.addItem(new HeaderOption(header, header));
			if (previousHeader != null && previousHeader.equalsIgnoreCase(header))
			{
				selectedIndex = headerAssignmentCombo.getItemCount() - 1;
			}
		}
		headerAssignmentCombo.setSelectedIndex(selectedIndex);
	}

	private static void setComboBoxMaximumWidth(JComboBox<?> comboBox)
	{
		comboBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, comboBox.getPreferredSize().height));
	}

	private static void addFullWidth(JPanel parent, JComponent component)
	{
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		Dimension maximum = component.getMaximumSize();
		component.setMaximumSize(new Dimension(Integer.MAX_VALUE, maximum.height));
		parent.add(component);
	}

	private String selectedHeader()
	{
		HeaderOption option = (HeaderOption) headerAssignmentCombo.getSelectedItem();
		return option != null ? option.header : null;
	}

	private void selectHeader(String header)
	{
		for (int i = 0; i < headerAssignmentCombo.getItemCount(); i++)
		{
			HeaderOption option = headerAssignmentCombo.getItemAt(i);
			if (header == null ? option.header == null : header.equalsIgnoreCase(option.header))
			{
				headerAssignmentCombo.setSelectedIndex(i);
				return;
			}
		}
	}

	private void addNpcFromInput()
	{
		String raw = newNpcInput.getText().trim();
		if (raw.isEmpty())
		{
			return;
		}

		try
		{
			NpcStyleProfile profile = plugin.addCustomProfile(raw, selectedHeader());
			activeProfileId = profile.getId();
			newNpcInput.setText("");
			rebuild();
		}
		catch (NumberFormatException e)
		{
			JOptionPane.showMessageDialog(this, "Enter a valid NPC ID or name.", "Invalid NPC", JOptionPane.ERROR_MESSAGE);
		}
	}

	private void moveSelectedNpc()
	{
		SelectorEntry selected = (SelectorEntry) npcSelectorCombo.getSelectedItem();
		if (selected == null || selected.sectionHeader)
		{
			return;
		}

		if (selected.savedProfileId != null)
		{
			plugin.setProfileHeader(selected.savedProfileId, selectedHeader());
		}
		else if (selected.catalogEntry != null)
		{
			plugin.setCatalogEntryHeader(selected.catalogEntry, selectedHeader());
		}
		refreshHeaderAssignmentCombo();
		rebuild();
	}

	private void addNpcSection()
	{
		String header = JOptionPane.showInputDialog(this, "Enter a section name:", "Add Section", JOptionPane.PLAIN_MESSAGE);
		if (header == null)
		{
			return;
		}
		if (!plugin.addNpcHeader(header))
		{
			JOptionPane.showMessageDialog(this, "Section names must be non-empty, unique, and not \"No Header\".",
				"Section Not Added",
				JOptionPane.WARNING_MESSAGE);
			return;
		}
		refreshHeaderAssignmentCombo();
		selectHeader(header.trim());
		rebuild();
	}

	private void deleteNpcSection()
	{
		List<String> headers = plugin.getNpcHeaders();
		if (headers.isEmpty())
		{
			return;
		}
		String header = (String) JOptionPane.showInputDialog(
			this,
			"Choose the section to remove:",
			"Remove Section",
			JOptionPane.PLAIN_MESSAGE,
			null,
			headers.toArray(),
			headers.get(0));
		if (header == null)
		{
			return;
		}

		Object[] options = {
			"Keep Monsters (Make Headerless)",
			"Delete / Suppress Entries",
			"Cancel"
		};
		int choice = JOptionPane.showOptionDialog(
			this,
			"Choose what to do with entries in \"" + header + "\":",
			"Remove Section",
			JOptionPane.DEFAULT_OPTION,
			JOptionPane.WARNING_MESSAGE,
			null,
			options,
			options[0]);
		if (choice == 0)
		{
			plugin.deleteNpcHeader(header, false);
		}
		else if (choice == 1)
		{
			plugin.deleteNpcHeader(header, true);
			activeProfileId = null;
		}
		else
		{
			return;
		}
		rebuild();
	}

	private void refreshNpcDropdown()
	{
		String query = newNpcInput.getText().trim();
		if (!query.isEmpty())
		{
			refreshNpcSearchDropdown(query);
			return;
		}

		npcSelectorCombo.removeAllItems();
		Map<String, List<SelectorEntry>> groupedEntries = new LinkedHashMap<>();
		Map<String, String> headerNames = new LinkedHashMap<>();
		for (String header : plugin.getNpcHeaders())
		{
			String key = header.toLowerCase(java.util.Locale.ROOT);
			groupedEntries.put(key, new ArrayList<>());
			headerNames.put(key, header);
		}

		List<SelectorEntry> headerlessEntries = new ArrayList<>();
		Set<String> seenIdentities = new HashSet<>();

		for (NpcPresets.CatalogEntry c : NpcPresets.CATALOG)
		{
			if (plugin.isCatalogEntrySuppressed(c))
			{
				continue;
			}
			NpcStyleProfile existing = plugin.findProfileForCatalog(c);
			String identity = NpcPresets.identityKey(c);
			if (!seenIdentities.add(identity))
			{
				continue;
			}
			String header = existing != null ? plugin.getProfileHeader(existing) : plugin.getCatalogEntryHeader(c);
			SelectorEntry selectorEntry = new SelectorEntry(
				c.getDisplayName(),
				c,
				existing != null ? existing.getId() : null);
			addGroupedEntry(selectorEntry, header, headerlessEntries, groupedEntries);
		}

		for (NpcStyleProfile profile : plugin.getNpcProfiles())
		{
			String identity = plugin.getProfileIdentityKey(profile);
			if (!seenIdentities.add(identity))
			{
				continue;
			}
			NpcPresets.CatalogEntry catalogEntry = findCatalogEntryForProfile(profile);
			SelectorEntry selectorEntry = new SelectorEntry(profileDisplayName(profile), catalogEntry, profile.getId());
			addGroupedEntry(selectorEntry, plugin.getProfileHeader(profile), headerlessEntries, groupedEntries);
		}

		for (SelectorEntry entry : headerlessEntries)
		{
			npcSelectorCombo.addItem(entry);
		}
		for (Map.Entry<String, List<SelectorEntry>> group : groupedEntries.entrySet())
		{
			if (group.getValue().isEmpty())
			{
				continue;
			}
			npcSelectorCombo.addItem(new SelectorEntry(headerNames.get(group.getKey())));
			for (SelectorEntry entry : group.getValue())
			{
				npcSelectorCombo.addItem(entry);
			}
		}

		int selectedIndex = -1;
		for (int i = 0; i < npcSelectorCombo.getItemCount(); i++)
		{
			SelectorEntry entry = npcSelectorCombo.getItemAt(i);
			if (!entry.sectionHeader && activeProfileId != null
				&& activeProfileId.equals(entry.savedProfileId))
			{
				selectedIndex = i;
				break;
			}
		}
		if (selectedIndex < 0)
		{
			for (int i = 0; i < npcSelectorCombo.getItemCount(); i++)
			{
				if (!npcSelectorCombo.getItemAt(i).sectionHeader)
				{
					selectedIndex = i;
					break;
				}
			}
		}
		if (selectedIndex >= 0)
		{
			npcSelectorCombo.setSelectedIndex(selectedIndex);
			lastSelectedSelectorEntry = npcSelectorCombo.getItemAt(selectedIndex);
			moveSelectedButton.setEnabled(true);
			if (lastSelectedSelectorEntry.savedProfileId != null)
			{
				activeProfileId = lastSelectedSelectorEntry.savedProfileId;
			}
		}
		else
		{
			lastSelectedSelectorEntry = null;
			moveSelectedButton.setEnabled(false);
		}
	}

	private void refreshSearchResults()
	{
		if (suppressEvents)
		{
			return;
		}

		boolean previousSuppressEvents = suppressEvents;
		suppressEvents = true;
		try
		{
			refreshNpcDropdown();
		}
		finally
		{
			suppressEvents = previousSuppressEvents;
		}
	}

	private void refreshNpcSearchDropdown(String query)
	{
		npcSelectorCombo.removeAllItems();
		MonsterIndex.SearchResults results = plugin.searchNpcIndex(query, BUNDLED_SEARCH_RESULT_LIMIT);
		boolean addedCuratedHeader = false;
		int selectedIndex = -1;
		for (NpcPresets.CatalogEntry catalogEntry : results.getCurated())
		{
			if (!addedCuratedHeader)
			{
				npcSelectorCombo.addItem(new SelectorEntry("Curated Presets"));
				addedCuratedHeader = true;
			}
			NpcStyleProfile existing = plugin.findProfileForCatalog(catalogEntry);
			String match = catalogEntry.getNpcId() != null
				? "ID: " + catalogEntry.getNpcId()
				: "Match: " + catalogEntry.getNamePattern();
			String label = catalogEntry.getDisplayName()
				+ " \u2022 " + match
				+ " \u2022 Radius: " + catalogEntry.getSuggestedRadius();
			SelectorEntry selectorEntry = new SelectorEntry(
				label,
				catalogEntry,
				existing != null ? existing.getId() : null);
			npcSelectorCombo.addItem(selectorEntry);
			if (existing != null && existing.getId().equals(activeProfileId))
			{
				selectedIndex = npcSelectorCombo.getItemCount() - 1;
			}
		}

		boolean addedBundledHeader = false;
		for (MonsterIndex.Entry monster : results.getBundled())
		{
			if (!addedBundledHeader)
			{
				npcSelectorCombo.addItem(new SelectorEntry("Bundled Mobs"));
				addedBundledHeader = true;
			}
			String idPreview = "ID: " + monster.getPrimaryId();
			if (monster.getAdditionalIdCount() > 0)
			{
				idPreview += " +" + monster.getAdditionalIdCount() + " IDs";
			}
			String label = monster.getName() + " \u2022 Lvl " + monster.getLevel() + " \u2022 " + idPreview;
			Integer npcId = monster.getExactNpcId();
			String namePattern = monster.getNamePatternForRule();
			NpcStyleProfile existing = plugin.findProfileByIdentity(npcId, namePattern);
			SelectorEntry selectorEntry = new SelectorEntry(
				label,
				null,
				existing != null ? existing.getId() : null,
				monster);
			npcSelectorCombo.addItem(selectorEntry);
			if (existing != null && existing.getId().equals(activeProfileId))
			{
				selectedIndex = npcSelectorCombo.getItemCount() - 1;
			}
		}

		if (npcSelectorCombo.getItemCount() == 0)
		{
			npcSelectorCombo.addItem(new SelectorEntry("No matches"));
		}
		if (selectedIndex >= 0)
		{
			npcSelectorCombo.setSelectedIndex(selectedIndex);
			lastSelectedSelectorEntry = npcSelectorCombo.getItemAt(selectedIndex);
			moveSelectedButton.setEnabled(true);
		}
		else
		{
			npcSelectorCombo.setSelectedIndex(-1);
			lastSelectedSelectorEntry = null;
			moveSelectedButton.setEnabled(false);
		}
	}

	private void addGroupedEntry(
		SelectorEntry entry,
		String header,
		List<SelectorEntry> headerlessEntries,
		Map<String, List<SelectorEntry>> groupedEntries)
	{
		if (header == null)
		{
			headerlessEntries.add(entry);
			return;
		}

		String key = header.toLowerCase(java.util.Locale.ROOT);
		List<SelectorEntry> group = groupedEntries.get(key);
		if (group == null)
		{
			headerlessEntries.add(entry);
			return;
		}
		group.add(entry);
	}

	private static String profileDisplayName(NpcStyleProfile profile)
	{
		String name = profile.getDisplayName();
		if (name != null && !name.trim().isEmpty())
		{
			return name;
		}
		return profile.getNpcId() != null ? "NPC #" + profile.getNpcId() : profile.getNamePattern();
	}

	private NpcPresets.CatalogEntry findCatalogEntryForProfile(NpcStyleProfile profile)
	{
		for (NpcPresets.CatalogEntry entry : NpcPresets.CATALOG)
		{
			if (entry.getNpcId() != null && entry.getNpcId().equals(profile.getNpcId()))
			{
				return entry;
			}
			if (entry.getNpcId() == null && profile.getNpcId() == null
				&& NpcPresets.normalizeNamePattern(entry.getNamePattern()) != null
				&& NpcPresets.normalizeNamePattern(entry.getNamePattern())
					.equals(NpcPresets.normalizeNamePattern(profile.getNamePattern())))
			{
				return entry;
			}
		}
		return null;
	}
	private NpcStyleProfile resolveActiveProfile()
	{
		if (activeProfileId != null)
		{
			for (NpcStyleProfile p : plugin.getNpcProfiles())
			{
				if (p.getId().equals(activeProfileId))
				{
					return p;
				}
			}
		}
		SelectorEntry selected = (SelectorEntry) npcSelectorCombo.getSelectedItem();
		if (selected != null)
		{
			if (selected.savedProfileId != null)
			{
				for (NpcStyleProfile p : plugin.getNpcProfiles())
				{
					if (p.getId().equals(selected.savedProfileId))
					{
						activeProfileId = p.getId();
						return p;
					}
				}
			}
			if (selected.catalogEntry != null)
			{
				NpcStyleProfile created = plugin.getOrCreateProfileForCatalog(selected.catalogEntry);
				activeProfileId = created.getId();
				return created;
			}
		}
		return null;
	}

	private void rebuildInspector()
	{
		inspectorContainer.removeAll();
		NpcStyleProfile profile = resolveActiveProfile();

		if (profile == null)
		{
			JLabel empty = new JLabel("Select an NPC above to inspect.");
			empty.setFont(FontManager.getRunescapeSmallFont());
			empty.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			empty.setAlignmentX(Component.LEFT_ALIGNMENT);
			activeFootprintBadge = null;
			addFullWidth(inspectorContainer, empty);
			return;
		}

		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.BRAND_ORANGE),
			new EmptyBorder(6, 6, 6, 6)
		));

		// Header: Enabled toggle + NPC Name + Delete override
		JPanel header = new JPanel(new BorderLayout(4, 0));
		header.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		header.setAlignmentX(Component.LEFT_ALIGNMENT);

		JCheckBox enabledBox = new JCheckBox(profile.getDisplayName(), profile.isEnabled());
		enabledBox.setFont(FontManager.getRunescapeBoldFont());
		enabledBox.setForeground(profile.isEnabled() ? Color.WHITE : Color.GRAY);
		enabledBox.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		enabledBox.setFocusable(false);
		enabledBox.addActionListener(e -> {
			profile.setEnabled(enabledBox.isSelected());
			plugin.savePresetsAndProfiles();
			rebuild();
		});
		header.add(enabledBox, BorderLayout.CENTER);

		JButton deleteBtn = new JButton("X");
		deleteBtn.setFont(FontManager.getRunescapeSmallFont());
		deleteBtn.setMargin(new Insets(0, 6, 0, 6));
		deleteBtn.setFocusable(false);
		deleteBtn.setToolTipText("Remove saved override");
		deleteBtn.addActionListener(e -> {
			plugin.deleteNpcProfile(profile.getId());
			activeProfileId = null;
			rebuild();
		});
		header.add(deleteBtn, BorderLayout.EAST);
		addFullWidth(card, header);
		updatePreviewCanvas(profile);

		JPanel metadataRow = new JPanel(new BorderLayout(4, 0));
		metadataRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		JLabel matchLabel = new JLabel("Match: " + profile.getMatchBadge());
		matchLabel.setFont(FontManager.getRunescapeSmallFont().deriveFont(Font.ITALIC));
		matchLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		matchLabel.setMinimumSize(new Dimension(0, matchLabel.getPreferredSize().height));
		metadataRow.add(matchLabel, BorderLayout.CENTER);
		activeFootprintBadge = new MetadataBadge(formatFootprintBadge(activePreviewTileSize, profile));
		activeFootprintBadge.setToolTipText(formatFootprintTooltip(activePreviewTileSize, profile));
		metadataRow.add(activeFootprintBadge, BorderLayout.EAST);
		addFullWidth(card, metadataRow);
		card.add(Box.createVerticalStrut(6));

		// Spinning 3D Preview Window
		addFullWidth(card, previewCanvas);
		card.add(Box.createVerticalStrut(6));

		// Per-NPC True Tile and Loot Tile color overrides
		JPanel colorGrid = new JPanel(new GridLayout(4, 1, 0, 3));
		colorGrid.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		addFullWidth(colorGrid, buildColorOverrideRow(
			"True Outline:",
			profile.getTrueTileOutlineColor(),
			plugin.getGlobalTrueOutlineColor(),
			c -> {
				profile.setTrueTileOutlineColor(c);
				plugin.savePresetsAndProfiles();
				rebuild();
			}
		));

		addFullWidth(colorGrid, buildColorOverrideRow(
			"True Fill:",
			profile.getTrueTileFillColor(),
			plugin.getGlobalTrueFillColor(),
			c -> {
				profile.setTrueTileFillColor(c);
				plugin.savePresetsAndProfiles();
				rebuild();
			}
		));

		addFullWidth(colorGrid, buildColorOverrideRow(
			"Loot Outline:",
			profile.getLootTileOutlineColor(),
			plugin.getGlobalLootOutlineColor(),
			c -> {
				profile.setLootTileOutlineColor(c);
				plugin.savePresetsAndProfiles();
				rebuild();
			}
		));

		addFullWidth(colorGrid, buildColorOverrideRow(
			"Loot Fill:",
			profile.getLootTileFillColor(),
			plugin.getGlobalLootFillColor(),
			c -> {
				profile.setLootTileFillColor(c);
				plugin.savePresetsAndProfiles();
				rebuild();
			}
		));

		addFullWidth(card, colorGrid);
		card.add(Box.createVerticalStrut(6));

		// Attached Rings Section
		JPanel ringsHeader = new JPanel(new BorderLayout(4, 0));
		ringsHeader.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		JLabel ringsLbl = new JLabel("Rings (" + profile.getRings().size() + ")");
		ringsLbl.setFont(FontManager.getRunescapeSmallFont());
		ringsLbl.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		ringsHeader.add(ringsLbl, BorderLayout.CENTER);

		JButton addRingBtn = new JButton("+ Ring");
		addRingBtn.setFont(FontManager.getRunescapeSmallFont());
		addRingBtn.setFocusable(false);
		addRingBtn.setMargin(new Insets(1, 5, 1, 5));
		addRingBtn.addActionListener(e -> showAddRingMenu(addRingBtn, profile));
		ringsHeader.add(addRingBtn, BorderLayout.EAST);

		addFullWidth(card, ringsHeader);

		for (int i = 0; i < profile.getRings().size(); i++)
		{
			AttachedRing ring = profile.getRings().get(i);
			final int idx = i;
			card.add(Box.createVerticalStrut(3));
			addFullWidth(card, buildAttachedRingRow(profile, ring, idx));
		}

		addFullWidth(inspectorContainer, card);
	}

	private void updatePreviewCanvas(NpcStyleProfile profile)
	{
		int fallbackSize = plugin.getProfileTileSizeFallback(profile);
		updatePreviewCanvas(profile, fallbackSize);
		plugin.resolvePreviewTileSize(profile, fallbackSize, resolvedSize -> {
			if (profile.getId().equals(activeProfileId))
			{
				updatePreviewCanvas(profile, resolvedSize);
				if (activeFootprintBadge != null)
				{
					activeFootprintBadge.setText(formatFootprintBadge(resolvedSize, profile));
					activeFootprintBadge.setToolTipText(formatFootprintTooltip(resolvedSize, profile));
				}
			}
		});
	}

	private void updatePreviewCanvas(NpcStyleProfile profile, int tileSize)
	{
		activePreviewTileSize = Math.max(1, tileSize);
		Color trueFill = profile.getTrueTileFillColor() != null
			? profile.getTrueTileFillColor()
			: plugin.getGlobalTrueFillColor();
		Color trueOutline = profile.getTrueTileOutlineColor() != null
			? profile.getTrueTileOutlineColor()
			: plugin.getGlobalTrueOutlineColor();
		Color lootFill = profile.getLootTileFillColor() != null
			? profile.getLootTileFillColor()
			: plugin.getGlobalLootFillColor();
		Color lootOutline = profile.getLootTileOutlineColor() != null
			? profile.getLootTileOutlineColor()
			: plugin.getGlobalLootOutlineColor();

		List<MarkerPreviewCanvas.PreviewRing> previewRings = new ArrayList<>();
		for (AttachedRing r : profile.getRings())
		{
			RingPreset preset = plugin.findPresetById(r.getPresetId());
			Color col = preset != null ? preset.getColor() : r.getCustomColor();
			int rad = r.getRadiusOverride() != null
				? r.getRadiusOverride()
				: (preset != null ? preset.getDefaultRadius() : 4);
			previewRings.add(new MarkerPreviewCanvas.PreviewRing(rad, col));
		}

		previewCanvas.updateState(
			activePreviewTileSize,
			plugin.isShowTrueTileGlobal(),
			trueFill,
			trueOutline,
			plugin.isShowLootTileGlobal(),
			plugin.getGlobalLootTileShape(),
			lootFill,
			lootOutline,
			previewRings
		);
	}

	private static String formatFootprintBadge(int tileSize, NpcStyleProfile profile)
	{
		String name = profile.getNpcId() != null
			? "ID " + profile.getNpcId()
			: profile.getDisplayName();
		if (name == null || name.isEmpty())
		{
			name = "NPC";
		}
		if (name.length() > 14)
		{
			name = name.substring(0, 11) + "...";
		}
		return tileSize + "x" + tileSize + " \u2022 " + name;
	}

	private static String formatFootprintTooltip(int tileSize, NpcStyleProfile profile)
	{
		String name = profile.getNpcId() != null
			? "ID " + profile.getNpcId()
			: profile.getDisplayName();
		return tileSize + "x" + tileSize + " \u2022 " + (name != null ? name : "NPC");
	}

	public void stopPreviewAnimation()
	{
		previewCanvas.stopAnimation();
	}
	private JPanel buildColorOverrideRow(
		String labelText,
		Color overrideColor,
		Color fallbackGlobalColor,
		Consumer<Color> onChange)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		JLabel lbl = new JLabel(labelText);
		lbl.setFont(FontManager.getRunescapeSmallFont());
		lbl.setForeground(overrideColor != null ? Color.WHITE : ColorScheme.LIGHT_GRAY_COLOR);
		lbl.setMinimumSize(new Dimension(0, lbl.getPreferredSize().height));
		row.add(lbl, BorderLayout.CENTER);

		JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		controls.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		Color displayColor = overrideColor != null ? overrideColor : fallbackGlobalColor;
		controls.add(createColorSwatch(displayColor, onChange));

		if (overrideColor != null)
		{
			JButton resetBtn = new JButton("Reset");
			resetBtn.setFont(FontManager.getRunescapeSmallFont());
			resetBtn.setMargin(new Insets(0, 3, 0, 3));
			resetBtn.setFocusable(false);
			resetBtn.addActionListener(e -> onChange.accept(null));
			controls.add(resetBtn);
		}
		else
		{
			JLabel globalTag = new JLabel("(Global)");
			globalTag.setFont(FontManager.getRunescapeSmallFont());
			globalTag.setForeground(Color.GRAY);
			controls.add(globalTag);
		}

		row.add(controls, BorderLayout.EAST);
		return row;
	}

	private JPanel buildAttachedRingRow(NpcStyleProfile profile, AttachedRing ring, int index)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setBackground(ColorScheme.DARK_GRAY_COLOR);
		row.setBorder(new EmptyBorder(2, 4, 2, 4));
		row.setAlignmentX(Component.LEFT_ALIGNMENT);

		RingPreset linkedPreset = ring.getPresetId() != null ? plugin.findPresetById(ring.getPresetId()) : null;
		Color effectiveColor = linkedPreset != null ? linkedPreset.getColor() : ring.getCustomColor();
		String ringName = linkedPreset != null
			? linkedPreset.getName()
			: (ring.getCustomLabel() != null ? ring.getCustomLabel() : "Custom Ring");
		int effectiveRadius = ring.getRadiusOverride() != null
			? ring.getRadiusOverride()
			: (linkedPreset != null ? linkedPreset.getDefaultRadius() : 4);

		JPanel left = new JPanel(new BorderLayout(4, 0));
		left.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel swatch = createColorSwatch(effectiveColor, c -> {
			if (linkedPreset != null)
			{
				linkedPreset.setColor(c);
			}
			else
			{
				ring.setCustomColor(c);
			}
			plugin.savePresetsAndProfiles();
			rebuild();
		});
		JPanel swatchWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
		swatchWrap.setBackground(ColorScheme.DARK_GRAY_COLOR);
		swatchWrap.add(swatch);
		left.add(swatchWrap, BorderLayout.WEST);

		JLabel title = new JLabel(ringName);
		title.setFont(FontManager.getRunescapeSmallFont());
		title.setForeground(Color.WHITE);
		title.setMinimumSize(new Dimension(0, title.getPreferredSize().height));
		title.setToolTipText(ringName);
		left.add(title, BorderLayout.CENTER);

		row.add(left, BorderLayout.CENTER);

		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
		right.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JSpinner radiusSpinner = new JSpinner(new SpinnerNumberModel(effectiveRadius, 1, 15, 1));
		radiusSpinner.setPreferredSize(new Dimension(40, 20));
		radiusSpinner.addChangeListener(e -> {
			ring.setRadiusOverride((Integer) radiusSpinner.getValue());
			plugin.savePresetsAndProfiles();
			updatePreviewCanvas(profile, activePreviewTileSize);
		});
		right.add(radiusSpinner);

		JButton removeBtn = new JButton("X");
		removeBtn.setFont(FontManager.getRunescapeSmallFont());
		removeBtn.setMargin(new Insets(0, 5, 0, 5));
		removeBtn.setFocusable(false);
		removeBtn.addActionListener(e -> {
			profile.getRings().remove(index);
			plugin.savePresetsAndProfiles();
			rebuild();
		});
		right.add(removeBtn);

		row.add(right, BorderLayout.EAST);
		return row;
	}

	private void showAddRingMenu(Component anchor, NpcStyleProfile profile)
	{
		JPopupMenu menu = new JPopupMenu();

		for (RingPreset preset : plugin.getRingPresets())
		{
			JMenuItem item = new JMenuItem("Preset: " + preset.getName() + " (" + preset.getDefaultRadius() + "t)");
			item.addActionListener(e -> {
				profile.getRings().add(AttachedRing.fromPreset(preset));
				plugin.savePresetsAndProfiles();
				rebuild();
			});
			menu.add(item);
		}

		if (!plugin.getRingPresets().isEmpty())
		{
			menu.addSeparator();
		}

		JMenuItem managePresets = new JMenuItem("+ Create / Edit Preset...");
		managePresets.addActionListener(e -> showPresetManagerDialog());
		menu.add(managePresets);

		JMenuItem customItem = new JMenuItem("Custom Ring...");
		customItem.addActionListener(e -> {
			profile.getRings().add(AttachedRing.custom("Custom", 4, new Color(255, 80, 80, 200)));
			plugin.savePresetsAndProfiles();
			rebuild();
		});
		menu.add(customItem);

		menu.show(anchor, 0, anchor.getHeight());
	}

	private void showPresetManagerDialog()
	{
		JComboBox<PresetDropdownItem> presetSelector = new JComboBox<>();
		presetSelector.addItem(new PresetDropdownItem("+ Create New Preset...", null));
		for (RingPreset preset : plugin.getRingPresets())
		{
			presetSelector.addItem(new PresetDropdownItem(preset.getName(), preset));
		}

		JTextField nameField = new JTextField(20);
		JSlider radiusSlider = new JSlider(1, 15, 4);
		radiusSlider.setMajorTickSpacing(2);
		radiusSlider.setMinorTickSpacing(1);
		radiusSlider.setPaintTicks(true);
		JLabel radiusValue = new JLabel("4 tiles");
		radiusSlider.addChangeListener(e -> radiusValue.setText(radiusSlider.getValue() + " tiles"));

		Color[] selectedColor = {new Color(255, 80, 80, 200)};
		JButton colorButton = new JButton("Choose Color...");
		colorButton.setBackground(selectedColor[0]);
		colorButton.addActionListener(e -> {
			RuneliteColorPicker picker = colorPickerManager.create(
				SwingUtilities.windowForComponent(this),
				selectedColor[0],
				"Select Ring Color",
				false
			);
			picker.setOnColorChange(color -> {
				selectedColor[0] = color;
				colorButton.setBackground(color);
			});
			picker.setVisible(true);
		});

		JPanel radiusControl = new JPanel(new BorderLayout(6, 0));
		radiusControl.add(radiusSlider, BorderLayout.CENTER);
		radiusControl.add(radiusValue, BorderLayout.EAST);

		JPanel fields = new JPanel(new GridLayout(0, 2, 6, 6));
		fields.add(new JLabel("Preset:"));
		fields.add(presetSelector);
		fields.add(new JLabel("Name:"));
		fields.add(nameField);
		fields.add(new JLabel("Default Radius:"));
		fields.add(radiusControl);
		fields.add(new JLabel("Color:"));
		fields.add(colorButton);

		JDialog dialog = new JDialog(
			SwingUtilities.windowForComponent(this),
			"Manage Ring Presets",
			Dialog.ModalityType.APPLICATION_MODAL);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

		JButton saveButton = new JButton("Create Preset");
		JButton deleteButton = new JButton("Delete Preset");
		deleteButton.setEnabled(false);
		JButton closeButton = new JButton("Close");

		presetSelector.addActionListener(e -> {
			PresetDropdownItem selected = (PresetDropdownItem) presetSelector.getSelectedItem();
			RingPreset preset = selected != null ? selected.preset : null;
			if (preset == null)
			{
				nameField.setText("New Ring Preset");
				radiusSlider.setValue(4);
				selectedColor[0] = new Color(255, 80, 80, 200);
			}
			else
			{
				nameField.setText(preset.getName());
				radiusSlider.setValue(preset.getDefaultRadius());
				selectedColor[0] = preset.getColor();
			}
			colorButton.setBackground(selectedColor[0]);
			saveButton.setText(preset == null ? "Create Preset" : "Save Changes");
			deleteButton.setEnabled(preset != null);
		});

		saveButton.addActionListener(e -> {
			String name = nameField.getText().trim();
			if (name.isEmpty())
			{
				JOptionPane.showMessageDialog(dialog, "Preset name cannot be empty.", "Invalid Preset", JOptionPane.WARNING_MESSAGE);
				return;
			}

			PresetDropdownItem selected = (PresetDropdownItem) presetSelector.getSelectedItem();
			RingPreset preset = selected != null ? selected.preset : null;
			if (preset == null)
			{
				plugin.addRingPreset(RingPreset.create(name, radiusSlider.getValue(), selectedColor[0]));
			}
			else
			{
				preset.setName(name);
				preset.setDefaultRadius(radiusSlider.getValue());
				preset.setColor(selectedColor[0]);
				plugin.savePresetsAndProfiles();
			}
			dialog.dispose();
			rebuild();
		});

		deleteButton.addActionListener(e -> {
			PresetDropdownItem selected = (PresetDropdownItem) presetSelector.getSelectedItem();
			if (selected == null || selected.preset == null)
			{
				return;
			}

			int confirmation = JOptionPane.showConfirmDialog(
				dialog,
				"Delete preset \"" + selected.preset.getName() + "\"?",
				"Delete Ring Preset",
				JOptionPane.YES_NO_OPTION);
			if (confirmation == JOptionPane.YES_OPTION)
			{
				plugin.deleteRingPreset(selected.preset.getId());
				dialog.dispose();
				rebuild();
			}
		});
		closeButton.addActionListener(e -> dialog.dispose());

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.add(deleteButton);
		buttons.add(saveButton);
		buttons.add(closeButton);

		JPanel content = new JPanel(new BorderLayout(0, 8));
		content.setBorder(new EmptyBorder(10, 10, 10, 10));
		content.add(fields, BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		dialog.setContentPane(content);
		dialog.getRootPane().setDefaultButton(saveButton);
		dialog.pack();
		dialog.setLocationRelativeTo(this);
		presetSelector.setSelectedIndex(0);
		dialog.setVisible(true);
	}

	private JPanel createColorSwatch(Color initialColor, Consumer<Color> onPicked)
	{
		JPanel swatch = new JPanel();
		swatch.setPreferredSize(new Dimension(14, 14));
		swatch.setBackground(new Color(initialColor.getRed(), initialColor.getGreen(), initialColor.getBlue()));
		swatch.setBorder(BorderFactory.createLineBorder(Color.WHITE));
		swatch.setToolTipText("Click to pick color & opacity");
		swatch.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				RuneliteColorPicker picker = colorPickerManager.create(
					SwingUtilities.windowForComponent(TerrainNpcPanel.this),
					initialColor,
					"Select Color",
					false
				);
				picker.setOnColorChange(onPicked);
				picker.setVisible(true);
			}
		});
		return swatch;
	}

}
