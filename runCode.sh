#!/bin/bash

files=(
    "data/pas/stealth/OneUnitSmallMaze.xml"
    "data/pas/stealth/TwoUnitSmallMaze.xml"
    "data/pas/stealth/BigMaze.xml"
)
total_occurrences=0 
for file in "${files[@]}"; do 
    file_occurrences=0 
    for i in {1..300}; do 
        echo "Running iteration $i for $file" 
        echo "$i/300"
        output=$(java -cp "./lib/*;." edu.cwru.sepia.Main2 "$file") 
        occurrences=$(echo "$output" | grep -o "The enemy was destroyed, you win!" | wc -l) 
        total_occurrences=$((total_occurrences + occurrences))
        file_occurrences=$((file_occurrences + occurrences))
    done 
    average_occurrences=$(echo "scale=2; $file_occurrences / 300" | bc) 
    win_percentage=$(echo "scale=2; $file_occurrences / 300 * 100" | bc) 
    echo "Success for $file. The average occurrences of 'The enemy was destroyed, you win!' is: $average_occurrences"
    echo "Win percentage for $file: $win_percentage%"
done 

overall_win_percentage=$(echo "scale=2; ($total_occurrences / (300 * ${#files[@]})) * 100" | bc)
echo "Overall win percentage: $overall_win_percentage%"
echo "Script Finished"








