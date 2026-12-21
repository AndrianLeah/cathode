"""The layers a thumbnail is made of, each as photocraft-cli steps: [(command, {parameters})].

A new layer goes on top and is selected, so a step that follows (a style, a rotation) acts on it. Sizes are pixels of
the 1920 x 1080 picture; a document has 72 pixels per inch, so a type size in points is one in pixels.
"""
from photocraft import H, W, path


def photo(source):
    """The photo, already cut to the picture's frame, as a smart object."""
    return [("file.placeEmbedded", {"path": path(source), "smartObject": True, "fit": False}),
            ("layer.setProps", {"name": "Photo"})]


def grade(contrast=0, vibrance=0, saturation=0, temperature=0, lift=0):
    """Contrast is an S curve through the middle, in levels at the quarter tones; lift moves the middle up."""
    steps = []
    if contrast or lift:
        points = [[0, 0], [64, 64 - contrast + lift // 2], [128, 128 + lift], [192, 192 + contrast + lift // 2],
                  [255, 255]]
        steps.append(("layer.newAdjustmentLayer.curves", {"points": points, "name": "Contrast"}))
    if vibrance or saturation or temperature:
        steps.append(("layer.newAdjustmentLayer.vibrance", {
            "vibrance": vibrance, "saturation": saturation, "temperature": temperature, "name": "Colour"}))
    return steps


def duotone(dark, middle, light, opacity=1.0):
    """The picture's light and dark mapped onto three colours."""
    return [("layer.newAdjustmentLayer.gradientMap", {
        "stops": [[0, dark], [0.5, middle], [1, light]], "name": "Duotone", "opacity": opacity})]


def flat(colour, name="Backdrop"):
    return [("layer.newFillLayer.solidColor", {"color": colour}), ("layer.setProps", {"name": name})]


def box(rect, colour, radius=0, opacity=1.0, name="Label"):
    red, green, blue = (int(colour[i:i + 2], 16) / 255 for i in (1, 3, 5))
    return [("shape.create", {"kind": "roundedRect", "rect": rect, "radii": radius, "stroke": None, "name": name,
                              "fill": [red, green, blue, opacity]})]


def frame(inset, width, colour="#FFFFFF"):
    return [("shape.create", {"kind": "rect", "rect": [inset, inset, W - 2 * inset, H - 2 * inset], "fill": None,
                              "stroke": {"width": width, "color": colour, "align": "inside"}, "name": "Frame"})]


def stroke_path(knots, width, colour, name):
    """A round-capped line through the knots: [x, y], or {"anchor", "in", "out"} for a curve."""
    return [("shape.create", {"kind": "path", "path": {"subpaths": [{"closed": False, "knots": knots}]},
                              "fill": None, "name": name,
                              "stroke": {"width": width, "color": colour, "align": "center", "cap": "round",
                                         "join": "round"}})]


def circle(x, y, r, width=16, colour="#FFFFFF"):
    """A circle drawn by hand round something: not quite round, its end past its start."""
    k = 0.56 * r
    return stroke_path([{"anchor": [x - 0.1 * r, y - r], "in": [x - k, y - r], "out": [x + 0.9 * k, y - 1.02 * r]},
                        {"anchor": [x + 1.02 * r, y], "in": [x + 1.03 * r, y - k], "out": [x + r, y + 1.1 * k]},
                        {"anchor": [x, y + 1.03 * r], "in": [x + k, y + 1.04 * r], "out": [x - 1.1 * k, y + 1.02 * r]},
                        {"anchor": [x - r, y + 0.03 * r], "in": [x - 1.03 * r, y + k], "out": [x - 0.97 * r, y - k]},
                        {"anchor": [x + 0.3 * r, y - 1.12 * r], "in": [x - 0.4 * r, y - 1.16 * r],
                         "out": [x + 0.3 * r, y - 1.12 * r]}], width, colour, name="Circle")


def polygon(points, colour, name):
    return [("shape.create", {"kind": "path", "path": {"subpaths": [{"closed": True, "knots": points}]},
                              "fill": colour, "stroke": None, "name": name})]


def text(words, x, y, size, font, colour="#FFFFFF", align="left", outline=None, shadow=None, **style):
    """Point text on the baseline y. outline is (width, colour); shadow is (opacity, distance, blur)."""
    steps = [("type.create", {"text": words, "x": x, "y": y, "align": align, "font": font, "size": size,
                              "color": colour, "name": words, **style})]
    if outline:
        steps.append(("layer.layerStyle.stroke", {"size": outline[0], "position": "outside", "color": outline[1]}))
    if shadow:
        steps.append(("layer.layerStyle.dropShadow", {"color": "#000000", "opacity": shadow[0], "angle": 90,
                                                      "distance": shadow[1], "size": shadow[2]}))
    return steps


def turn(degrees, about):
    return [("edit.transform", {"rotate": degrees, "reference": list(about)})]


def cutout(around, scale, move, outline):
    """The selected photo's subject alone, as a sticker with an outline. around is a loose line about the subject, tight
    only where the photo's subject runs into what it stands on; then it is scaled about its middle and moved."""
    return [("layer.rasterize.smartObject", {}),
            ("select.subject", {}),
            ("select.lasso", {"points": around, "mode": "intersect"}),
            ("layer.layerMask.revealSelection", {}),
            ("select.deselect", {}),
            ("edit.transform", {"scaleX": scale, "scaleY": scale, "dx": move[0], "dy": move[1]}),
            ("layer.layerStyle.stroke", {"size": outline[0], "position": "outside", "color": outline[1]})]


def dim(opacity):
    """Darkens the whole picture, for words on a busy one."""
    return flat("#000000", "Dim") + [("layer.setProps", {"opacity": opacity})]


def erase(rect, name="Retouch"):
    """Fills rect from what surrounds it, on a layer of its own: takes a maker's name off a thing. The photo is a smart
    object, which cannot be painted on, so a pixel copy of it is filled from and then removed."""
    x, y, w, h = rect
    return [("layer.select", {"name": "Photo"}),
            ("layer.duplicate", {"name": "Pixels"}),
            ("layer.rasterize.smartObject", {}),
            ("select.rect", {"x": x, "y": y, "width": w, "height": h, "feather": 2}),
            ("edit.contentAwareFill", {"sampling": "auto", "output": "new"}),
            ("layer.setProps", {"name": name}),
            ("select.deselect", {}),
            ("layer.select", {"name": "Pixels"}),
            ("layer.delete", {}),
            ("layer.select", {"name": name})]
