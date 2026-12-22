-- Schéma exact d'une base de Popote 1.5 (.NET MAUI, EF Core), relevé sur l'app. Une instruction par ligne.
CREATE TABLE "Ingredients" ( "Id" INTEGER NOT NULL CONSTRAINT "PK_Ingredients" PRIMARY KEY AUTOINCREMENT, "Name" TEXT NOT NULL, "Aisle" TEXT NULL );
CREATE TABLE "Recipes" ( "Id" INTEGER NOT NULL CONSTRAINT "PK_Recipes" PRIMARY KEY AUTOINCREMENT, "Title" TEXT NOT NULL, "Instructions" TEXT NULL, "Servings" INTEGER NOT NULL, "PrepMinutes" INTEGER NULL, "CookMinutes" INTEGER NULL, "PhotoPath" TEXT NULL, "CreatedAt" TEXT NOT NULL , "IsFavorite" INTEGER NOT NULL DEFAULT 0, "Notes" TEXT NULL);
CREATE TABLE "Tags" ( "Id" INTEGER NOT NULL CONSTRAINT "PK_Tags" PRIMARY KEY AUTOINCREMENT, "Name" TEXT NOT NULL );
CREATE TABLE "RecipeIngredients" ( "Id" INTEGER NOT NULL CONSTRAINT "PK_RecipeIngredients" PRIMARY KEY AUTOINCREMENT, "RecipeId" INTEGER NOT NULL, "IngredientId" INTEGER NOT NULL, "Quantity" REAL NOT NULL, "Unit" TEXT NULL, CONSTRAINT "FK_RecipeIngredients_Ingredients_IngredientId" FOREIGN KEY ("IngredientId") REFERENCES "Ingredients" ("Id") ON DELETE CASCADE, CONSTRAINT "FK_RecipeIngredients_Recipes_RecipeId" FOREIGN KEY ("RecipeId") REFERENCES "Recipes" ("Id") ON DELETE CASCADE );
CREATE TABLE "RecipeTags" ( "RecipeId" INTEGER NOT NULL, "TagId" INTEGER NOT NULL, CONSTRAINT "PK_RecipeTags" PRIMARY KEY ("RecipeId", "TagId"), CONSTRAINT "FK_RecipeTags_Recipes_RecipeId" FOREIGN KEY ("RecipeId") REFERENCES "Recipes" ("Id") ON DELETE CASCADE, CONSTRAINT "FK_RecipeTags_Tags_TagId" FOREIGN KEY ("TagId") REFERENCES "Tags" ("Id") ON DELETE CASCADE );
CREATE UNIQUE INDEX "IX_Ingredients_Name" ON "Ingredients" ("Name");
CREATE INDEX "IX_RecipeIngredients_IngredientId" ON "RecipeIngredients" ("IngredientId");
CREATE INDEX "IX_RecipeIngredients_RecipeId" ON "RecipeIngredients" ("RecipeId");
CREATE INDEX "IX_RecipeTags_TagId" ON "RecipeTags" ("TagId");
CREATE TABLE "PlannedMeals" ( "Id" INTEGER NOT NULL CONSTRAINT "PK_PlannedMeals" PRIMARY KEY AUTOINCREMENT, "Date" TEXT NOT NULL, "RecipeId" INTEGER NOT NULL, CONSTRAINT "FK_PlannedMeals_Recipes_RecipeId" FOREIGN KEY ("RecipeId") REFERENCES "Recipes" ("Id") ON DELETE CASCADE );
CREATE INDEX "IX_PlannedMeals_RecipeId" ON "PlannedMeals" ("RecipeId");
CREATE TABLE "ShoppingListItems" ( "Id" INTEGER NOT NULL CONSTRAINT "PK_ShoppingListItems" PRIMARY KEY AUTOINCREMENT, "Name" TEXT NOT NULL, "Aisle" TEXT NULL, "Quantity" REAL NOT NULL, "Unit" TEXT NULL, "IsChecked" INTEGER NOT NULL, "IsManual" INTEGER NOT NULL );
