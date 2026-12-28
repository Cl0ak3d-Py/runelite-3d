package com.meatparker.terrainnpcmarkers;

import com.meatparker.terrainnpcmarkers.GroundNpcHighlightConfig.LootTileShape;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.Timer;
import net.runelite.client.ui.ColorScheme;

public class MarkerPreviewCanvas extends JPanel
{
	public static class PreviewRing
	{
		public final int radius;
		public final Color color;

		public PreviewRing(int radius, Color color)
		{
			this.radius = radius;
			this.color = color;
		}
	}

	private int tileSize = 1;
	private boolean showTrueTile = true;
	private Color trueFill = new Color(0, 255, 255, 90);
	private Color trueOutline = new Color(0, 255, 255, 220);

	private boolean showLootTile = false;
	private LootTileShape lootShape = LootTileShape.FULL_SQUARE;
	private Color lootFill = new Color(255, 255, 0, 90);
	private Color lootOutline = new Color(255, 255, 0, 220);

	private List<PreviewRing> rings = new ArrayList<>();
	private double yawRadians = Math.toRadians(35);
	private final Timer spinTimer;

	public MarkerPreviewCanvas()
	{
		setPreferredSize(new Dimension(200, 150));
		setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
		setBackground(new Color(22, 22, 22));

		spinTimer = new Timer(33, e -> {
			yawRadians = (yawRadians + 0.025) % (Math.PI * 2.0);
			repaint();
		});
		addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0)
			{
				if (isShowing())
				{
					spinTimer.start();
				}
				else
				{
					spinTimer.stop();
				}
			}
		});
	}

	public void stopAnimation()
	{
		spinTimer.stop();
	}

	public void updateState(
		int tileSize,
		boolean showTrueTile,
		Color trueFill,
		Color trueOutline,
		boolean showLootTile,
		LootTileShape lootShape,
		Color lootFill,
		Color lootOutline,
		List<PreviewRing> rings)
	{
		this.tileSize = Math.max(1, tileSize);
		this.showTrueTile = showTrueTile;
		this.trueFill = trueFill;
		this.trueOutline = trueOutline;
		this.showLootTile = showLootTile;
		this.lootShape = lootShape;
		this.lootFill = lootFill;
		this.lootOutline = lootOutline;
		this.rings = rings != null ? rings : new ArrayList<>();
		repaint();
	}

	private Point2D.Double project(double wx, double wy, double wz, double scale, double cx, double cy)
	{
		double cos = Math.cos(yawRadians);
		double sin = Math.sin(yawRadians);
		double rx = wx * cos - wz * sin;
		double rz = wx * sin + wz * cos;

		double pitch = Math.toRadians(36);
		double sx = cx + rx * scale;
		double sy = cy + (rz * Math.sin(pitch) - wy * Math.cos(pitch)) * scale;
		return new Point2D.Double(sx, sy);
	}
	@Override
	protected void paintComponent(Graphics g)
	{
		super.paintComponent(g);
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		int w = getWidth();
		int h = getHeight();
		g2.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
		g2.drawRect(0, 0, w - 1, h - 1);

		int maxRing = 0;
		for (PreviewRing r : rings)
		{
			if (r.radius > maxRing)
			{
				maxRing = r.radius;
			}
		}

		double totalSpan = tileSize + (maxRing * 2) + 1.5;
		double scale = Math.min(w, h) / (totalSpan * 1.38);
		double cx = w / 2.0;
		double cy = h * 0.58;

		// Subtle reference grid
		int gridHalf = (int) Math.ceil(totalSpan / 2.0);
		g2.setColor(new Color(42, 42, 42));
		g2.setStroke(new BasicStroke(1f));
		for (int i = -gridHalf; i <= gridHalf; i++)
		{
			Point2D.Double a1 = project(i, 0, -gridHalf, scale, cx, cy);
			Point2D.Double a2 = project(i, 0, gridHalf, scale, cx, cy);
			g2.drawLine((int) a1.x, (int) a1.y, (int) a2.x, (int) a2.y);

			Point2D.Double b1 = project(-gridHalf, 0, i, scale, cx, cy);
			Point2D.Double b2 = project(gridHalf, 0, i, scale, cx, cy);
			g2.drawLine((int) b1.x, (int) b1.y, (int) b2.x, (int) b2.y);
		}

		double halfFoot = tileSize / 2.0;
		double lx0 = -halfFoot;
		double lz0 = -halfFoot;
		double lx1 = lx0 + 1.0;
		double lz1 = lz0 + 1.0;
		boolean replaceSwWithLoot = TileHighlightPolicy.shouldRenderLootTile(showTrueTile, showLootTile, tileSize);

		if (showTrueTile)
		{
			Area trueArea = new Area(buildGroundQuad(-halfFoot, -halfFoot, halfFoot, halfFoot, scale, cx, cy));
			if (replaceSwWithLoot)
			{
				trueArea.subtract(new Area(buildGroundQuad(lx0, lz0, lx1, lz1, scale, cx, cy)));
				if (lootShape == LootTileShape.DIAGONAL_CORNER)
				{
					trueArea.add(new Area(buildGroundTriangle(
						lx1, lz0,
						lx1, lz1,
						lx0, lz1,
						scale, cx, cy
					)));
				}
			}

			if (trueFill.getAlpha() > 0)
			{
				g2.setColor(trueFill);
				g2.fill(trueArea);
			}
			if (trueOutline.getAlpha() > 0)
			{
				g2.setColor(trueOutline);
				g2.setStroke(new BasicStroke(2f));
				if (replaceSwWithLoot)
				{
					drawGroundLine(g2, -halfFoot, halfFoot, halfFoot, halfFoot, scale, cx, cy);
					drawGroundLine(g2, halfFoot, -halfFoot, halfFoot, halfFoot, scale, cx, cy);
					if (tileSize > 1)
					{
						drawGroundLine(g2, lx1, -halfFoot, halfFoot, -halfFoot, scale, cx, cy);
						drawGroundLine(g2, -halfFoot, lz1, -halfFoot, halfFoot, scale, cx, cy);
					}
				}
				else
				{
					g2.draw(buildGroundQuad(-halfFoot, -halfFoot, halfFoot, halfFoot, scale, cx, cy));
				}
			}
		}

		if (replaceSwWithLoot)
		{
			Polygon lootPoly = lootShape == LootTileShape.DIAGONAL_CORNER
				? buildGroundTriangle(
					lx0, lz0,
					lx1, lz0,
					lx0, lz1,
					scale, cx, cy)
				: buildGroundQuad(lx0, lz0, lx1, lz1, scale, cx, cy);

			if (lootFill.getAlpha() > 0)
			{
				g2.setColor(lootFill);
				g2.fillPolygon(lootPoly);
			}
			if (lootOutline.getAlpha() > 0)
			{
				g2.setColor(lootOutline);
				g2.setStroke(new BasicStroke(2f));
				g2.drawPolygon(lootPoly);
			}
		}

		drawGroundedNpcPawn(g2, scale, cx, cy, trueOutline);

		// Keep ring outlines visible above the pawn.
		g2.setStroke(new BasicStroke(1.8f));
		for (PreviewRing r : rings)
		{
			if (r.radius <= 0 || r.color.getAlpha() <= 0)
			{
				continue;
			}
			double span = halfFoot + r.radius;
			Polygon ringPoly = buildGroundQuad(-span, -span, span, span, scale, cx, cy);
			g2.setColor(r.color);
			g2.drawPolygon(ringPoly);
		}

		g2.dispose();
	}

	private Polygon buildGroundQuad(double x0, double z0, double x1, double z1, double scale, double cx, double cy)
	{
		Point2D.Double p0 = project(x0, 0, z0, scale, cx, cy);
		Point2D.Double p1 = project(x1, 0, z0, scale, cx, cy);
		Point2D.Double p2 = project(x1, 0, z1, scale, cx, cy);
		Point2D.Double p3 = project(x0, 0, z1, scale, cx, cy);
		return new Polygon(
			new int[]{(int) p0.x, (int) p1.x, (int) p2.x, (int) p3.x},
			new int[]{(int) p0.y, (int) p1.y, (int) p2.y, (int) p3.y},
			4
		);
	}

	private Polygon buildGroundTriangle(
		double x0,
		double z0,
		double x1,
		double z1,
		double x2,
		double z2,
		double scale,
		double cx,
		double cy)
	{
		Point2D.Double p0 = project(x0, 0, z0, scale, cx, cy);
		Point2D.Double p1 = project(x1, 0, z1, scale, cx, cy);
		Point2D.Double p2 = project(x2, 0, z2, scale, cx, cy);
		return new Polygon(
			new int[]{(int) p0.x, (int) p1.x, (int) p2.x},
			new int[]{(int) p0.y, (int) p1.y, (int) p2.y},
			3
		);
	}

	private void drawGroundLine(
		Graphics2D g2,
		double x0,
		double z0,
		double x1,
		double z1,
		double scale,
		double cx,
		double cy)
	{
		Point2D.Double p0 = project(x0, 0, z0, scale, cx, cy);
		Point2D.Double p1 = project(x1, 0, z1, scale, cx, cy);
		g2.drawLine((int) p0.x, (int) p0.y, (int) p1.x, (int) p1.y);
	}

	private void drawGroundedNpcPawn(Graphics2D g2, double scale, double cx, double cy, Color outline)
	{
		double[] cornerX = {-1, 1, 1, -1};
		double[] cornerZ = {-1, -1, 1, 1};
		double[] radii = {0.28, 0.21, 0.28};
		double[] heights = {0.0, 0.12, 0.42};
		Point2D.Double[][] levels = new Point2D.Double[3][4];
		double cos = Math.cos(yawRadians);
		double sin = Math.sin(yawRadians);
		for (int level = 0; level < levels.length; level++)
		{
			for (int i = 0; i < 4; i++)
			{
				levels[level][i] = project(
					cornerX[i] * radii[level],
					heights[level],
					cornerZ[i] * radii[level],
					scale,
					cx,
					cy);
			}
		}

		Point2D.Double shadowCenter = project(0, 0, 0, scale, cx, cy);
		g2.setColor(new Color(0, 0, 0, 35));
		g2.fill(new Ellipse2D.Double(shadowCenter.x - scale * 0.42, shadowCenter.y - scale * 0.11,
			scale * 0.84, scale * 0.30));
		g2.setColor(new Color(0, 0, 0, 70));
		g2.fill(new Ellipse2D.Double(shadowCenter.x - scale * 0.27, shadowCenter.y - scale * 0.06,
			scale * 0.54, scale * 0.19));

		g2.setStroke(new BasicStroke(1f));
		for (int level = 0; level < 2; level++)
		{
			for (int i = 0; i < 4; i++)
			{
				int next = (i + 1) % 4;
				double faceDepth = (cornerX[i] * sin + cornerZ[i] * cos
					+ cornerX[next] * sin + cornerZ[next] * cos) / 2.0;
				if (faceDepth >= 0)
				{
					Polygon face = new Polygon(
						new int[]{
							(int) levels[level][i].x,
							(int) levels[level][next].x,
							(int) levels[level + 1][next].x,
							(int) levels[level + 1][i].x
						},
						new int[]{
							(int) levels[level][i].y,
							(int) levels[level][next].y,
							(int) levels[level + 1][next].y,
							(int) levels[level + 1][i].y
						},
						4);
					g2.setColor(shadeFacet(i, level));
					g2.fillPolygon(face);
					g2.setColor(outline);
					g2.drawPolygon(face);
				}
			}
		}

		Point2D.Double apex = project(0, 1.08, 0, scale, cx, cy);
		for (int i = 0; i < 4; i++)
		{
			int next = (i + 1) % 4;
			double faceDepth = (cornerX[i] * sin + cornerZ[i] * cos
				+ cornerX[next] * sin + cornerZ[next] * cos) / 2.0;
			if (faceDepth >= 0)
			{
				Polygon face = new Polygon(
					new int[]{
						(int) levels[2][i].x,
						(int) levels[2][next].x,
						(int) apex.x
					},
					new int[]{
						(int) levels[2][i].y,
						(int) levels[2][next].y,
						(int) apex.y
					},
					3);
				g2.setColor(shadeFacet(i, 2));
				g2.fillPolygon(face);
				g2.setColor(outline);
				g2.drawPolygon(face);
			}
		}
	}

	private Color shadeFacet(int side, int level)
	{
		double light = 0.98 + 0.20 * Math.cos(yawRadians + (side + 0.5) * Math.PI / 2.0);
		light += level * 0.025;
		return new Color(
			(int) Math.min(255, 72 * light),
			(int) Math.min(255, 79 * light),
			(int) Math.min(255, 89 * light));
	}
}
