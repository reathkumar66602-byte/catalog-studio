package com.catalogstudio.shoot.service;

public final class ShootPrompt {

    private ShootPrompt() {}

    public static String forKind(String kind, String modelAge) {
        return forKind(kind, modelAge, false, ShootOptions.DEFAULT_MEESHO_BACKGROUND);
    }

    public static String forKind(String kind, String modelAge, boolean whiteBackground) {
        return forKind(kind, modelAge, whiteBackground, ShootOptions.DEFAULT_MEESHO_BACKGROUND);
    }

    public static String forKind(String kind, String modelAge, boolean whiteBackground, String meeshoBackground) {
        return forKind(kind, modelAge, whiteBackground, meeshoBackground, ShootOptions.DEFAULT_MODEL_GENDER);
    }

    public static String forKind(
            String kind,
            String modelAge,
            boolean whiteBackground,
            String meeshoBackground,
            String modelGender
    ) {
        String gender = ShootOptions.modelGender(modelGender);
        String frontPose = "MALE".equals(gender)
                ? "Front view of the same product. If a model is wearing it, the male model faces the camera "
                        + "in a natural confident menswear catalog pose — relaxed shoulders, natural warm smile, "
                        + "arms relaxed naturally at the sides or one hand casually in pocket."
                : "Front view of the same product. If a model is wearing it, the model faces the camera "
                        + "in a natural flattering catalog pose — relaxed shoulders, soft smile, "
                        + "one hand lightly near the hair or waist only when it looks natural and modest.";
        String angle = switch (kind) {
            case "FRONT" -> frontPose;
            case "BACK" -> "Back view. If a model is wearing it, the model is turned away. Follow the back reference photo for the garment back.";
            case "SIDE" -> "Three-quarter side view of the same product.";
            case "SHOP" -> whiteBackground
                    ? "Full catalog view of the same product. Do not zoom in."
                    : "Lifestyle photograph in a bright styled setting. Do not zoom in.";
            case "MARKETPLACE", "MEESHO" -> "Catalog view of the same product.";
            default -> throw new IllegalArgumentException("Unknown shoot kind: " + kind);
        };
        return base(modelAge, gender) + " " + background(whiteBackground, meeshoBackground) + " " + angle;
    }

    private static String background(boolean whiteBackground, String meeshoBackground) {
        if (whiteBackground) {
            return "The entire background behind the model and garment must be pure white, RGB 255 255 255. "
                    + "No cream, beige, grey, pastel, floor, wall, room, or coloured backdrop. "
                    + "No background shadow. This set is for Flipkart and Amazon.";
        }
        return meeshoScene(meeshoBackground);
    }

    private static String meeshoScene(String meeshoBackground) {
        String choice = ShootOptions.meeshoBackground(meeshoBackground);
        if ("AUTO".equals(choice)) {
            return "Place the model in a beautiful styled Meesho scene, not a plain studio. "
                    + "Study the garment colour, print, fabric, occasion, and style in the reference photo, "
                    + "then choose one beautiful Indian lifestyle background that flatters this exact outfit. "
                    + "Examples: festive home with marigolds and brass lamps for ethnic or festive wear; "
                    + "sunlit living room with sofa and plants for everyday wear; "
                    + "bright courtyard or veranda for light summer looks. "
                    + "Pick the single best match for this cloth — do not default to a plain beige wall. "
                    + "The backdrop must show depth and decor with soft creamy bokeh behind the model. "
                    + "Do not use a seamless paper sweep, a plain beige wall, a plain cream wall, or an empty studio. "
                    + "The background must not be plain white or pure white. This set is for Meesho.";
        }
        String scene = switch (choice) {
            case "FESTIVE_HOME" -> "a warm festive Indian home interior: hanging yellow and orange marigold garlands, "
                    + "soft warm fairy lights, a traditional brass oil lamp or diya stand, "
                    + "and a wooden console with festive decor under soft golden indoor light with gentle depth of field";
            case "LIVING_ROOM" -> "a sunlit modern Indian living room with a cream sofa, tall green plants in woven baskets, "
                    + "floor-length beige curtains, light flooring, and soft diffused daylight";
            case "COURTYARD" -> "a bright Indian home courtyard or veranda with plants, warm natural daylight, "
                    + "soft shadows, and lifestyle depth";
            default -> "a beautiful styled Indian home interior with furniture, plants, curtains, and colour";
        };
        return "Place the model in a beautiful styled Meesho scene, not a plain studio. "
                + "Use this exact setting: " + scene + ". "
                + "Keep soft shallow depth of field so the model and garment stay sharp and the backdrop gently blurs. "
                + "The backdrop must show depth and decor. Do not use a seamless paper sweep, a plain beige wall, "
                + "a plain cream wall, or an empty studio. "
                + "The background must not be plain white or pure white. This set is for Meesho.";
    }

    private static String base(String modelAge, String modelGender) {
        String identityLine;
        String groomingLine;
        if ("MALE".equals(modelGender)) {
            String subject = ShootOptions.childAge(modelAge)
                    ? "Indian boy"
                    : ShootOptions.teenAge(modelAge)
                            ? "Indian teenage boy"
                            : "50+".equals(modelAge) ? "older Indian man" : "Indian man";
            identityLine = "The model MUST be a male Indian model (" + subject + "). "
                    + "Strictly male only — NEVER generate a woman, girl, or female model. ";
            groomingLine = "When the male model is wearing the garment, he must look handsome, confident, and realistic: "
                    + "flattering masculine Indian catalog face, healthy natural skin with real texture, neat well-groomed men's hair, "
                    + "warm confident smile, photogenic eyes — modest everyday menswear styling appropriate for his age. ";
        } else if ("FEMALE".equals(modelGender)) {
            String subject = ShootOptions.childAge(modelAge)
                    ? "Indian girl"
                    : ShootOptions.teenAge(modelAge)
                            ? "Indian teenage girl"
                            : "50+".equals(modelAge) ? "older Indian woman" : "Indian woman";
            identityLine = "The model MUST be a female Indian model (" + subject + "). "
                    + "Strictly female only — NEVER generate a man, boy, or male model. ";
            groomingLine = "When the female model is wearing the garment, she must look cute, beautiful, and realistic: "
                    + "flattering catalog face, healthy glowing natural skin with real texture, neat well-groomed hair with soft volume, "
                    + "warm natural soft smile, photogenic eyes — still modest everyday styling appropriate for her age. ";
        } else {
            identityLine = "The model must be Indian: an Indian woman, man, girl, boy, or older adult who strictly matches the garment's gender "
                    + "(use an Indian man or boy for menswear/boyswear; an Indian woman or girl for womenswear/girlswear). ";
            groomingLine = "When a person is wearing the garment, the model must look cute, beautiful, and realistic: "
                    + "flattering catalog face, healthy glowing natural skin with real texture, neat well-groomed hair with soft volume, "
                    + "warm natural soft smile, photogenic eyes — still modest everyday styling appropriate for the model's age. ";
        }
        return "Photorealistic commercial fashion catalog photograph for an Indian online clothing store, "
                + "shot like a real DSLR Meesho or Flipkart model shoot — sharp garment detail, natural skin texture, "
                + "not plastic CGI, not over-smoothed beauty filter, not cartoon. "
                + "Recreate the exact garment from the reference photo: same colour, print, embroidery, fabric, pattern, and design. "
                + "Do not redesign the product. "
                + ageLine(modelAge, modelGender) + " "
                + identityLine
                + "Do not use a European, East Asian, African, or any non-Indian model. "
                + "South Asian Indian facial features only. "
                + groomingLine
                + "Soft professional fashion lighting, sharp focus on the face and outfit. "
                + "Modest everyday catalog styling, fully clothed, clean light, no text, no watermark, "
                + "and no extra accessories that hide the product. "
                + framing();
    }

    private static String framing() {
        return "Match the frame to the reference photo, whatever product it shows. "
                + "A full outfit on a person must include the head, hands, and hem. "
                + "A single piece such as a top, bottom, saree, lehenga, dupatta, kurta, dress, footwear, bag, or jewellery must show that entire piece. "
                + "A flat lay, hanging garment, or close product photo must keep that same kind of shot and include every edge. "
                + "When several products are in the reference, keep every product fully visible. "
                + "Never zoom in. Leave clear space on all four sides. Do not crop or cut off any part of the product.";
    }

    private static String ageLine(String modelAge, String modelGender) {
        String range = "50+".equals(modelAge) ? "50 years or older" : modelAge + " years";
        if ("MALE".equals(modelGender)) {
            if (ShootOptions.childAge(modelAge)) {
                return "The model is a cute, cheerful Indian boy in the " + range
                        + " age range, photographed as a modest boys' clothing catalog. "
                        + "Strictly a male child / boy model. Neat boy's haircut, bright cheerful smile, "
                        + "camera-friendly kidswear catalog look — everyday boys' kidswear only, fully modest.";
            }
            if (ShootOptions.teenAge(modelAge)) {
                return "The model is a handsome, fresh-faced Indian teenage boy in the " + range
                        + " age range, photographed as a modest teen boys' clothing catalog. "
                        + "Strictly a male teen model. Attractive youthful masculine Indian face, clear healthy natural skin, "
                        + "neat short hair, confident natural smile — realistic polished teen menswear catalog look.";
            }
            if ("50+".equals(modelAge)) {
                return "The model is a handsome, dignified older Indian man, 50 years or older: "
                        + "strictly a male model, attractive mature masculine Indian face, healthy natural skin, "
                        + "well-groomed men's hair, warm confident smile — realistic polished commercial menswear catalog look.";
            }
            return "The model is a handsome Indian male fashion model (Indian man) in the " + range
                    + " age range: strictly a male model, attractive masculine South Asian Indian face, clear healthy natural skin with realistic texture, "
                    + "well-groomed neat men's hairstyle, warm confident smile, natural athletic build — "
                    + "polished commercial menswear catalog look like a premium Meesho or Flipkart menswear model shoot.";
        }
        if ("FEMALE".equals(modelGender)) {
            if (ShootOptions.childAge(modelAge)) {
                return "The model is a cute, beautiful, adorable Indian girl in the " + range
                        + " age range, photographed as a modest girls' clothing catalog. "
                        + "Strictly a female child / girl model. Cute photogenic face, neat hair, bright cheerful smile, "
                        + "camera-friendly kidswear catalog look — everyday girls' kidswear only, fully modest.";
            }
            if (ShootOptions.teenAge(modelAge)) {
                return "The model is a cute, beautiful, fresh-faced Indian teenage girl in the " + range
                        + " age range, photographed as a modest teen girls' clothing catalog. "
                        + "Strictly a female teen model. Attractive youthful Indian face, clear glowing natural skin, soft neat hair with gentle volume, "
                        + "warm natural smile, photogenic and camera-friendly — realistic polished teen fashion catalog look.";
            }
            if ("50+".equals(modelAge)) {
                return "The model is a beautiful, graceful, elegant older Indian woman, 50 years or older: "
                        + "strictly a female model, attractive mature Indian face, clear healthy natural skin, well-groomed hair, warm pleasant smile, "
                        + "photogenic and camera-friendly — realistic polished commercial womenswear catalog look.";
            }
            return "The model is a cute, beautiful Indian female fashion model (Indian woman) in the " + range
                    + " age range: strictly a female model, attractive South Asian Indian face, clear glowing natural skin with realistic texture, "
                    + "well-groomed soft voluminous hair, pleasant soft natural smile, photogenic eyes, "
                    + "camera-friendly and highly realistic — polished commercial womenswear catalog look like a premium Meesho or Flipkart model shoot.";
        }
        if (ShootOptions.childAge(modelAge)) {
            return "The model is a cute, beautiful, adorable Indian child in the " + range
                    + " age range, photographed as a modest children's clothing catalog. "
                    + "Cute photogenic face, soft healthy realistic features, neat hair, bright cheerful smile, "
                    + "camera-friendly kidswear catalog look — everyday kidswear only, fully modest.";
        }
        if (ShootOptions.teenAge(modelAge)) {
            return "The model is a cute, beautiful, fresh-faced Indian teenager in the " + range
                    + " age range, photographed as a modest teen clothing catalog. "
                    + "Attractive youthful Indian face, clear glowing natural skin, soft neat hair with gentle volume, "
                    + "warm natural smile, photogenic and camera-friendly — realistic polished teen fashion catalog look.";
        }
        if ("50+".equals(modelAge)) {
            return "The model is a beautiful, graceful, elegant older Indian adult, 50 years or older: "
                    + "attractive mature Indian face, clear healthy natural skin, well-groomed hair, warm pleasant smile, "
                    + "photogenic and camera-friendly — realistic polished commercial catalog look.";
        }
        return "The model is a cute, beautiful Indian adult fashion model in the " + range
                + " age range: attractive South Asian Indian face, clear glowing natural skin with realistic texture, "
                + "well-groomed soft voluminous hair, pleasant soft natural smile, photogenic eyes, "
                + "camera-friendly and highly realistic — polished commercial catalog look like a premium Meesho or Flipkart model shoot.";
    }
}
